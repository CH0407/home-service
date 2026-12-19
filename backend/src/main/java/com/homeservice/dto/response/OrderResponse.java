package com.homeservice.dto.response;

import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.PaymentChannel;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

/** 订单响应。 */
public record OrderResponse(
        Long id,
        String orderNo,
        Long userId,
        Long itemId,
        String itemNameSnapshot,
        Long staffId,
        String staffName,
        String staffPhone,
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
        LocalDateTime startedAt,
        List<String> servicePhotos,
        LocalDateTime completedAt,
        LocalDateTime cancelledAt,
        OperatorType cancelledBy,
        String cancelReason,
        Integer cancelFeeFen,
        Long refundedFen,
        boolean paid,
        PaymentChannel paymentChannel,
        String remark,
        LocalDateTime createdAt
) {

    private static final TypeReference<List<String>> PHOTO_LIST = new TypeReference<>() {
    };
    /** 仅用于把 service_photos 的 JSON 数组还原成列表。 */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    public static OrderResponse from(ServiceOrder order, String staffName) {
        return from(order, staffName, null, false, null, order.getContactPhone());
    }

    public static OrderResponse from(ServiceOrder order, String staffName,
                                     boolean paid, PaymentChannel paymentChannel) {
        return from(order, staffName, null, paid, paymentChannel, order.getContactPhone());
    }

    public static OrderResponse from(ServiceOrder order, String staffName, String staffPhone,
                                     boolean paid, PaymentChannel paymentChannel, String visibleContactPhone) {
        return new OrderResponse(order.getId(), order.getOrderNo(), order.getUserId(), order.getItemId(),
                order.getItemNameSnapshot(), order.getStaffId(), staffName, staffPhone, order.getContactName(),
                visibleContactPhone, order.getAddressText(), order.getUnitPriceFen(), order.getQuantity(),
                order.getTotalAmountFen(), order.getStatus(), order.getServiceStartAt(), order.getServiceEndAt(),
                order.getAcceptedAt(), order.getStartedAt(), readPhotos(order.getServicePhotos()),
                order.getCompletedAt(), order.getCancelledAt(), order.getCancelledBy(), order.getCancelReason(),
                order.getCancelFeeFen(), order.getRefundedFen(), paid, paymentChannel,
                order.getRemark(), order.getCreatedAt());
    }

    private static List<String> readPhotos(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return JSON.readValue(json, PHOTO_LIST);
    }
}
