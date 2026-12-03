package com.homeservice.entity;

import com.homeservice.entity.enums.AuditResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 审计日志（表 audit_log）；只追加，不提供修改/删除。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "audit_log")
public class AuditLog extends BaseEntity {

    @Column(name = "operator_id")
    private Long operatorId;

    @Column(name = "operator_username", nullable = false, length = 50)
    private String operatorUsername;

    /** AUTH / ORDER / ITEM / STAFF / REFUND / PERMISSION / CONFIG。 */
    @Column(name = "module", nullable = false, length = 30)
    private String module;

    /** CREATE / UPDATE / AUDIT / REASSIGN / REFUND / RESET / LOGIN。 */
    @Column(name = "action", nullable = false, length = 30)
    private String action;

    /** 对象类型，逻辑引用（多态），不建外键。 */
    @Column(name = "target_type", length = 30)
    private String targetType;

    @Column(name = "target_id")
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 20)
    private AuditResult result = AuditResult.SUCCESS;

    @Column(name = "ip", length = 45)
    private String ip;

    /** 变更前后值等结构化明细（JSON 字符串）；禁止写入密码、Token、身份证原文。 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail", columnDefinition = "json")
    private String detail;

    @Column(name = "note", length = 500)
    private String note;
}
