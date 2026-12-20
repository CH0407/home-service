package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.RefundCreateRequest;
import com.homeservice.dto.response.RefundResponse;
import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.OrderRefund;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.RefundStatus;
import com.homeservice.entity.enums.PaymentChannel;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.OrderRefundRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 退款：记录退款单，订单状态不变。
 *
 * <p>MOCK 渠道直接记为 SUCCESS；真实渠道尚未接入退款网关时记为 PROCESSING，
 * 由人工在渠道侧完成退款，避免因渠道未接入而阻塞订单取消、改派等主流程。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RefundService {

    private static final DateTimeFormatter REFUND_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String PENDING_CHANNEL_REASON = "真实支付渠道待人工完成退款";

    private final ServiceOrderRepository orderRepository;
    private final OrderPaymentRepository paymentRepository;
    private final OrderRefundRepository refundRepository;
    private final AuditLogService auditLogService;

    public List<RefundResponse> list(Long orderId) {
        requireOrder(orderId);
        return refundRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .map(RefundResponse::from)
                .toList();
    }

    /** 客户查看本人订单的退款记录；管理员可查看全部。 */
    public List<RefundResponse> listForCustomer(AuthUser operator, Long orderId) {
        ServiceOrder order = requireOrder(orderId);
        boolean admin = operator.role() == UserRole.ADMIN || operator.role() == UserRole.SUPER_ADMIN;
        if (!admin && !order.getUserId().equals(operator.id())) {
            throw new BizException(80005, "无权查看该订单退款记录", HttpStatus.FORBIDDEN);
        }
        return list(orderId);
    }

    /** 退款：锁订单行后校验可退余额，避免并发退款超额。 */
    @Transactional
    public RefundResponse create(AuthUser operator, Long orderId, RefundCreateRequest request) {
        ServiceOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
        // 已完成订单只走客服投诉补偿，不再支持任何形式的退款（含部分退款）
        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new BizException(80002, "已完成订单不支持退款，请通过客服投诉处理", HttpStatus.CONFLICT);
        }
        OrderRefund saved = issueRefund(order, request.amountFen(), request.reason().trim(), operator.id());
        if (saved == null) {
            throw new BizException(110001, "退款金额必须大于 0", HttpStatus.CONFLICT);
        }
        auditLogService.record(operator, "ORDER", "REFUND", "SERVICE_ORDER", orderId,
                "退款 " + saved.getAmountFen() + " 分（" + saved.getStatus() + "），原因：" + saved.getReason());
        return RefundResponse.from(saved);
    }

    /**
     * 在当前事务内为已支付订单生成退款单并累加订单已退金额。
     *
     * <p>调用方需已锁定订单行。MOCK 渠道立即成功；真实渠道记为 PROCESSING 待人工退款。
     * 退款单生成即占用订单的已退金额额度，防止重复退款。</p>
     *
     * @return 生成的退款单；金额小于等于 0 时返回 null
     */
    @Transactional
    public OrderRefund issueRefund(ServiceOrder order, long amountFen, String reason, Long operatorId) {
        if (amountFen <= 0) {
            return null;
        }
        OrderPayment payment = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .filter(item -> item.getStatus() == PaymentStatus.SUCCESS)
                .findFirst()
                .orElseThrow(() -> new BizException(110002, "订单暂无成功支付记录", HttpStatus.CONFLICT));
        long refunded = order.getRefundedFen() == null ? 0 : order.getRefundedFen();
        long refundable = payment.getAmountFen() - refunded;
        if (amountFen > refundable) {
            throw new BizException(110001, "退款金额超出可退范围", HttpStatus.CONFLICT);
        }
        boolean mock = payment.getChannel() == PaymentChannel.MOCK;
        OrderRefund refund = new OrderRefund();
        refund.setRefundNo(generateRefundNo());
        refund.setPaymentId(payment.getId());
        refund.setOrderId(order.getId());
        refund.setAmountFen(amountFen);
        refund.setReason(reason.length() > 200 ? reason.substring(0, 200) : reason);
        refund.setStatus(mock ? RefundStatus.SUCCESS : RefundStatus.PROCESSING);
        refund.setOperatorId(operatorId);
        if (mock) {
            refund.setFinishedAt(LocalDateTime.now());
        } else {
            refund.setFailReason(PENDING_CHANNEL_REASON);
        }
        OrderRefund saved = refundRepository.save(refund);

        order.setRefundedFen(refunded + amountFen);
        orderRepository.save(order);
        return saved;
    }

    /**
     * 重复支付等独立到账场景：不校验订单可退余额，直接按该笔到账金额登记退款。
     */
    @Transactional
    public OrderRefund issueStandaloneRefund(ServiceOrder order, OrderPayment payment, String reason) {
        boolean mock = payment.getChannel() == PaymentChannel.MOCK;
        OrderRefund refund = new OrderRefund();
        refund.setRefundNo(generateRefundNo());
        refund.setPaymentId(payment.getId());
        refund.setOrderId(order.getId());
        refund.setAmountFen(payment.getAmountFen());
        refund.setReason(reason);
        refund.setStatus(mock ? RefundStatus.SUCCESS : RefundStatus.PROCESSING);
        if (mock) {
            refund.setFinishedAt(LocalDateTime.now());
        } else {
            refund.setFailReason(PENDING_CHANNEL_REASON);
        }
        OrderRefund saved = refundRepository.save(refund);
        long refunded = order.getRefundedFen() == null ? 0L : order.getRefundedFen();
        order.setRefundedFen(refunded + payment.getAmountFen());
        orderRepository.save(order);
        return saved;
    }

    private ServiceOrder requireOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
    }

    private String generateRefundNo() {
        String base = "RF" + LocalDateTime.now().format(REFUND_NO_FORMATTER);
        for (int i = 0; i < 5; i++) {
            String candidate = base + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
            if (!refundRepository.existsByRefundNo(candidate)) {
                return candidate;
            }
        }
        throw new BizException(50001, "退款单号生成失败，请稍后重试", HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
