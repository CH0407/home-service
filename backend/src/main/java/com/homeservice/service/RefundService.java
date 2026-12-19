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

/** 退款：记录退款单，订单状态不变。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RefundService {

    private static final DateTimeFormatter REFUND_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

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
        OrderPayment payment = paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .filter(item -> item.getStatus() == PaymentStatus.SUCCESS)
                .findFirst()
                .orElseThrow(() -> new BizException(110002, "订单暂无成功支付记录", HttpStatus.CONFLICT));
        long refunded = order.getRefundedFen() == null ? 0 : order.getRefundedFen();
        long refundable = payment.getAmountFen() - refunded;
        if (request.amountFen() > refundable) {
            throw new BizException(110001, "退款金额超出可退范围", HttpStatus.CONFLICT);
        }
        if (payment.getChannel() != PaymentChannel.MOCK) {
            throw new BizException(110003, "真实支付渠道退款适配器尚未配置，不能直接标记退款成功",
                    HttpStatus.CONFLICT);
        }

        OrderRefund refund = new OrderRefund();
        refund.setRefundNo(generateRefundNo());
        refund.setPaymentId(payment.getId());
        refund.setOrderId(orderId);
        refund.setAmountFen(request.amountFen());
        refund.setReason(request.reason().trim());
        refund.setStatus(RefundStatus.SUCCESS);
        refund.setOperatorId(operator.id());
        refund.setFinishedAt(LocalDateTime.now());
        OrderRefund saved = refundRepository.save(refund);

        order.setRefundedFen(refunded + request.amountFen());
        orderRepository.save(order);
        auditLogService.record(operator, "ORDER", "REFUND", "SERVICE_ORDER", orderId,
                "退款 " + saved.getAmountFen() + " 分，原因：" + refund.getReason());
        return RefundResponse.from(saved);
    }

    private ServiceOrder requireOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
    }

    private String generateRefundNo() {
        String base = "RF" + LocalDateTime.now().format(REFUND_NO_FORMATTER);
        return base + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
