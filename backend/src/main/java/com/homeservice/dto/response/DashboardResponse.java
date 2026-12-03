package com.homeservice.dto.response;

import java.util.List;

/** 工作台摘要，字段与前端 DashboardView 对齐。 */
public record DashboardResponse(
        long itemCount,
        long staffCount,
        long orderCount,
        long appointmentCount,
        long revenueFen,
        List<OrderResponse> recentOrders,
        List<AppointmentResponse> recentAppointments,
        List<NotificationResponse> recentNotifications
) {
}
