package com.homeservice.entity.enums;

/** staff.status：服务人员状态（准入 + 履约合并视图），见 docs/03-数据库.md 5.1。 */
public enum StaffStatus {
    /** 待审核：入驻申请已提交，未公开。 */
    PENDING_REVIEW,
    /** 已驳回 / 资质失效 / 风控下线，未公开。 */
    REJECTED,
    /** 空闲：已公开可接单。 */
    IDLE,
    /** 已预订：履约中。 */
    BOOKED,
    /** 已成交：服务完成，等待系统回流到 IDLE。 */
    SERVED
}
