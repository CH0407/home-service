package com.homeservice.entity.enums;

/** notification.type：通知业务类型。 */
public enum NotificationType {
    /** 入驻申请相关。 */
    APPLICATION,
    /** 审核结果。 */
    AUDIT,
    /** 订单状态变化。 */
    ORDER,
    /** 改约提醒。 */
    RESCHEDULE,
    /** 系统通知。 */
    SYSTEM
}
