package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.RefundCreateRequest;
import com.homeservice.dto.response.RefundResponse;
import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.OrderRefund;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.entity.enums.RefundStatus;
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

    public List<RefundResponse> list(Long orderId) {
        requireOrder(orderId);
        return refundRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .map(RefundResponse::from)
                .toList();
    }

    /** 退款：锁订单行后校验可退余额，避免并发退款超额。 */
    @Transactional
    public RefundResponse create(AuthUser operator, Long orderId, RefundCreateRequest request) {
        ServiceOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
        OrderPayment payment = paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .filter(item -> item.getStatus() == PaymentStatus.SUCCESS)
                .findFirst()
                .orElseThrow(() -> new BizException(110002, "订单暂无成功支付记录", HttpStatus.CONFLICT));

        long refunded = order.getRefundedFen() == null ? 0 : order.getRefundedFen();
        long refundable = payment.getAmountFen() - refunded;
        if (request.amountFen() > refundable) {
            throw new BizException(110001, "退款金额超出可退范围", HttpStatus.CONFLICT);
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
