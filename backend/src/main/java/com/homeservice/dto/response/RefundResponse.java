package com.homeservice.dto.response;

import com.homeservice.entity.OrderRefund;
import com.homeservice.entity.enums.RefundStatus;

import java.time.LocalDateTime;

/** 退款记录响应。 */
public record RefundResponse(
        Long id,
        String refundNo,
        Long paymentId,
        Long orderId,
        Long amountFen,
        String reason,
        RefundStatus status,
        Long operatorId,
        String failReason,
        LocalDateTime finishedAt,
        LocalDateTime createdAt
) {

    public static RefundResponse from(OrderRefund refund) {
        return new RefundResponse(refund.getId(), refund.getRefundNo(), refund.getPaymentId(), refund.getOrderId(),
                refund.getAmountFen(), refund.getReason(), refund.getStatus(), refund.getOperatorId(),
                refund.getFailReason(), refund.getFinishedAt(), refund.getCreatedAt());
    }
}
