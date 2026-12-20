package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.PaymentCallbackRequest;
import com.homeservice.dto.request.PaymentCreateRequest;
import com.homeservice.dto.response.PaymentResponse;
import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.PaymentChannel;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.payment.PaymentGateway;
import com.homeservice.payment.PaymentGatewayResult;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 支付：仅已确认订单可支付；支付结果不改变订单状态。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private static final DateTimeFormatter PAYMENT_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final ServiceOrderRepository orderRepository;
    private final OrderPaymentRepository paymentRepository;
    private final RefundService refundService;
    /** 已注册的渠道网关；未接入的渠道（微信/支付宝）不会出现在这里，支付单保持待支付。 */
    private final List<PaymentGateway> paymentGateways;

    /** 回调验签密钥，只从环境变量或本地占位配置读取。 */
    @Value("${app.payment.callback-secret:dev-only-change-me}")
    private String callbackSecret;

    @Transactional(rollbackFor = Exception.class)
    public PaymentResponse create(AuthUser operator, Long orderId, PaymentCreateRequest request) {
        if (operator.role() == UserRole.ADMIN || operator.role() == UserRole.SUPER_ADMIN) {
            throw new BizException(1003, "管理员不参与交易", HttpStatus.FORBIDDEN);
        }
        // 与取消/服务开始共用订单行锁，避免支付、取消并发时出现已取消订单收款。
        ServiceOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
        if (!order.getUserId().equals(operator.id())) {
            throw new BizException(80005, "无权支付该订单", HttpStatus.FORBIDDEN);
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new BizException(80002, "仅已确认订单可支付", HttpStatus.CONFLICT);
        }
        if (paymentRepository.existsByOrderIdAndStatus(orderId, PaymentStatus.SUCCESS)) {
            throw new BizException(150002, "该订单已支付成功", HttpStatus.CONFLICT);
        }
        // 同一订单只保留一笔待支付单：旧待支付单关闭，避免真实渠道下多笔支付同时成功造成重复扣款。
        for (OrderPayment pending : paymentRepository.findByOrderIdAndStatus(orderId, PaymentStatus.PENDING)) {
            pending.setStatus(PaymentStatus.FAILED);
            pending.setFailReason("已被新的支付请求替代");
            paymentRepository.save(pending);
        }

        OrderPayment payment = new OrderPayment();
        payment.setPaymentNo(generatePaymentNo());
        payment.setOrderId(orderId);
        payment.setUserId(operator.id());
        payment.setChannel(request.channel());
        payment.setAmountFen(order.getTotalAmountFen());
        payment.setStatus(PaymentStatus.PENDING);
        PaymentGateway gateway = gatewayFor(request.channel());
        if (gateway == null) {
            throw new BizException(150005, "该支付渠道尚未配置，请使用可用的支付方式", HttpStatus.CONFLICT);
        }
        // 只有已注册网关才能创建支付；MOCK 在 dev/test 中直接模拟成功。
        PaymentGatewayResult result = gateway.create(payment.getPaymentNo(), payment.getAmountFen());
        if (result.success()) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setExternalTradeNo(result.externalTradeNo());
            payment.setPaidAt(LocalDateTime.now());
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailReason(result.failReason());
        }
        try {
            paymentRepository.saveAndFlush(payment);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(150002, "该订单已支付成功", HttpStatus.CONFLICT);
        }
        return PaymentResponse.from(payment);
    }

    public PaymentResponse get(AuthUser operator, Long orderId, Long paymentId) {
        ServiceOrder order = requireOrder(orderId);
        boolean admin = operator.role() == UserRole.ADMIN || operator.role() == UserRole.SUPER_ADMIN;
        if (!admin && !order.getUserId().equals(operator.id())) {
            throw new BizException(80005, "无权查看该支付记录", HttpStatus.FORBIDDEN);
        }
        return paymentRepository.findByIdAndOrderId(paymentId, orderId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new BizException(150003, "支付单不存在", HttpStatus.NOT_FOUND));
    }

    /** 管理端订单详情使用。 */
    public List<PaymentResponse> listByOrder(Long orderId) {
        requireOrder(orderId);
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    /** 渠道回调：验签 + 幂等；锁订单行校验订单状态，已关闭/重复支付自动登记退款。 */
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponse callback(PaymentCallbackRequest request) {
        verifySignature(request);
        if (request.status() != PaymentStatus.SUCCESS && request.status() != PaymentStatus.FAILED) {
            throw new BizException(150004, "回调状态不支持", HttpStatus.BAD_REQUEST);
        }
        OrderPayment payment = paymentRepository.findByPaymentNo(request.paymentNo())
                .orElseThrow(() -> new BizException(150003, "支付单不存在", HttpStatus.NOT_FOUND));
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return PaymentResponse.from(payment);
        }
        if (!payment.getAmountFen().equals(request.amountFen())) {
            throw new BizException(150001, "支付金额与订单金额不一致", HttpStatus.CONFLICT);
        }
        // 与取消/退款共用订单行锁，串行化回调与订单状态变更。
        ServiceOrder order = orderRepository.findByIdForUpdate(payment.getOrderId())
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));

        payment.setExternalTradeNo(request.externalTradeNo());
        if (request.status() == PaymentStatus.FAILED) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailReason("渠道返回支付失败");
            paymentRepository.saveAndFlush(payment);
            return PaymentResponse.from(payment);
        }

        boolean duplicatePaid = paymentRepository.existsByOrderIdAndStatus(payment.getOrderId(), PaymentStatus.SUCCESS);
        payment.setPaidAt(LocalDateTime.now());
        payment.setFailReason(null);
        if (duplicatePaid) {
            // 同一订单已有其他成功支付单，本笔属于重复扣款：不置为 SUCCESS（唯一索引兜底），直接登记退款。
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailReason("订单已由其他支付单完成支付，重复支付自动登记退款");
            paymentRepository.saveAndFlush(payment);
            refundService.issueStandaloneRefund(order, payment, "重复支付自动退款");
            return PaymentResponse.from(payment);
        }
        payment.setStatus(PaymentStatus.SUCCESS);
        try {
            paymentRepository.saveAndFlush(payment);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(150002, "该订单已支付成功", HttpStatus.CONFLICT);
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            // 订单在支付完成前已被取消/关闭：资金到账后自动登记全额退款，避免无服务扣款。
            refundService.issueRefund(order, payment.getAmountFen(), "订单已关闭后到账自动退款", null);
        }
        return PaymentResponse.from(payment);
    }

    private void verifySignature(PaymentCallbackRequest request) {
        if (request.sign() == null || request.sign().isBlank()) {
            throw new BizException(150004, "支付回调验签失败", HttpStatus.BAD_REQUEST);
        }
        String payload = request.paymentNo() + "|" + request.externalTradeNo() + "|"
                + request.amountFen() + "|" + request.status().name();
        String expected = hmac(payload);
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = request.sign().trim().toLowerCase().getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expectedBytes, actualBytes)) {
            throw new BizException(150004, "支付回调验签失败", HttpStatus.BAD_REQUEST);
        }
    }

    private String hmac(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(callbackSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new BizException(50001, "支付回调验签失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private ServiceOrder requireOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
    }

    /** 按渠道查找网关；未接入的渠道返回 null，由人工/回调完成支付结果。 */
    private PaymentGateway gatewayFor(PaymentChannel channel) {
        for (PaymentGateway gateway : paymentGateways) {
            if (gateway.channel() == channel) {
                return gateway;
            }
        }
        return null;
    }

    private String generatePaymentNo() {
        String base = "PAY" + LocalDateTime.now().format(PAYMENT_NO_FORMATTER);
        for (int i = 0; i < 5; i++) {
            String candidate = base + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
            if (!paymentRepository.existsByPaymentNo(candidate)) {
                return candidate;
            }
        }
        throw new BizException(50001, "支付单号生成失败，请稍后重试", HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
