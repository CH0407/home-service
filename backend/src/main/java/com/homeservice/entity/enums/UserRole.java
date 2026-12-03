package com.homeservice.entity.enums;

/** sys_user.role：账号角色码，与数据库 CHECK 约束一致。 */
public enum UserRole {
    /** 客户（注册默认角色）。 */
    USER,
    /** 服务人员（入驻审核通过后升级）。 */
    STAFF,
    /** 平台管理员。 */
    ADMIN,
    /** 超级管理员 / 风控合规。 */
    SUPER_ADMIN
}
