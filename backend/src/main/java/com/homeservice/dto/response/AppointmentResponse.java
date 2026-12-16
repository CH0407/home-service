package com.homeservice.dto.response;

import com.homeservice.entity.Appointment;
import com.homeservice.entity.enums.AppointmentStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 预约响应，字段与前端 AppointmentListView / FormView 对齐。 */
public record AppointmentResponse(
        Long id,
        Long itemId,
        String itemName,
        LocalDate serviceDate,
        String timeSlot,
        AppointmentStatus status,
        Long orderId,
        String customerName,
        String customerPhone,
        String address,
        String note,
        LocalDateTime createdAt
) {

    public static AppointmentResponse from(Appointment appointment) {
        return new AppointmentResponse(
                appointment.getId(),
                appointment.getItemId(),
                appointment.getItemNameSnapshot(),
                appointment.getServiceDate(),
                appointment.getTimeSlot(),
                appointment.getStatus(),
                appointment.getOrderId(),
                appointment.getCustomerName(),
                appointment.getCustomerPhone(),
                appointment.getAddress(),
                appointment.getNote(),
                appointment.getCreatedAt());
    }
}
