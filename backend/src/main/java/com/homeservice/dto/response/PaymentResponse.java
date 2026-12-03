package com.homeservice.dto.response;

import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.enums.PaymentChannel;
import com.homeservice.entity.enums.PaymentStatus;

import java.time.LocalDateTime;

/** 支付单响应。 */
public record PaymentResponse(
        Long id,
        String paymentNo,
        Long orderId,
        PaymentChannel channel,
        Long amountFen,
        PaymentStatus status,
        String externalTradeNo,
        LocalDateTime paidAt,
        String failReason,
        LocalDateTime createdAt
) {

    public static PaymentResponse from(OrderPayment payment) {
        return new PaymentResponse(payment.getId(), payment.getPaymentNo(), payment.getOrderId(),
                payment.getChannel(), payment.getAmountFen(), payment.getStatus(), payment.getExternalTradeNo(),
                payment.getPaidAt(), payment.getFailReason(), payment.getCreatedAt());
    }
}
