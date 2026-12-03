package com.homeservice.dto.response;

import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderStatus;

import java.time.LocalDateTime;

/** 订单响应。 */
public record OrderResponse(
        Long id,
        String orderNo,
        Long userId,
        Long itemId,
        String itemNameSnapshot,
        Long staffId,
        String staffName,
        String contactName,
        String contactPhone,
        String addressText,
        Integer unitPriceFen,
        Integer quantity,
        Long totalAmountFen,
        OrderStatus status,
        LocalDateTime serviceStartAt,
        LocalDateTime serviceEndAt,
        LocalDateTime acceptedAt,
        LocalDateTime completedAt,
        LocalDateTime cancelledAt,
        OperatorType cancelledBy,
        String cancelReason,
        Integer cancelFeeFen,
        Integer refundedFen,
        String remark,
        LocalDateTime createdAt
) {

    public static OrderResponse from(ServiceOrder order, String staffName) {
        return new OrderResponse(order.getId(), order.getOrderNo(), order.getUserId(), order.getItemId(),
                order.getItemNameSnapshot(), order.getStaffId(), staffName, order.getContactName(),
                order.getContactPhone(), order.getAddressText(), order.getUnitPriceFen(), order.getQuantity(),
                order.getTotalAmountFen(), order.getStatus(), order.getServiceStartAt(), order.getServiceEndAt(),
                order.getAcceptedAt(), order.getCompletedAt(), order.getCancelledAt(), order.getCancelledBy(),
                order.getCancelReason(), order.getCancelFeeFen(), order.getRefundedFen(), order.getRemark(),
                order.getCreatedAt());
    }
}
