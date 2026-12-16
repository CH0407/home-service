package com.homeservice.entity.enums;

/** appointment.status：预约单状态。 */
public enum AppointmentStatus {
    /** 待确认。 */
    PENDING_CONFIRM,
    /** 已确认。 */
    CONFIRMED,
    /** 已完成。 */
    COMPLETED,
    /** 已取消。 */
    CANCELLED,
    /** 已转订单：已转换为正式订单，终态（V20）。 */
    CONVERTED
}
