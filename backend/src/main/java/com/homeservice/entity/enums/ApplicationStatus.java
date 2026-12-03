package com.homeservice.entity.enums;

/** staff_application.status：入驻申请审核状态。 */
public enum ApplicationStatus {
    /** 待审核。 */
    PENDING,
    /** 审核通过（同时生成 staff 档案）。 */
    APPROVED,
    /** 审核驳回（必须填写理由）。 */
    REJECTED
}
