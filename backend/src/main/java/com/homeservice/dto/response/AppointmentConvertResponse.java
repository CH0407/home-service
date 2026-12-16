package com.homeservice.dto.response;

import com.homeservice.entity.enums.AppointmentStatus;

/** 预约转订单结果：预约转为 CONVERTED 并关联生成的订单。 */
public record AppointmentConvertResponse(
        Long appointmentId,
        AppointmentStatus status,
        Long orderId,
        String orderNo
) {
}
