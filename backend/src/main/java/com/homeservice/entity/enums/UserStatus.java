package com.homeservice.entity.enums;

/** sys_user.status：账号状态码。 */
public enum UserStatus {
    /** 正常。 */
    ACTIVE,
    /** 受限（部分操作被禁止）。 */
    RESTRICTED,
    /** 拉黑。 */
    BLOCKED
}
