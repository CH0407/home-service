package com.jiazheng.homeservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 审核操作日志实体：记录每一次审核操作的操作人、操作时间与操作备注
 */
@Getter
@Setter
@Entity
@Table(name = "audit_log")
public class AuditLog {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 操作人账号 */
    @Column(nullable = false, length = 20)
    private String operatorUsername;

    /** 操作人昵称 */
    @Column(length = 50)
    private String operatorName;

    /** 操作类型：审核通过 / 驳回申请 */
    @Column(nullable = false, length = 30)
    private String action;

    /** 操作对象类型 */
    @Column(nullable = false, length = 30)
    private String targetType;

    /** 操作对象主键 */
    @Column(nullable = false)
    private Long targetId;

    /** 操作对象名称（申请人姓名） */
    @Column(length = 50)
    private String targetName;

    /** 操作备注 */
    @Column(length = 500)
    private String note;

    /** 操作时间 */
    @Column(nullable = false)
    private LocalDateTime createdAt;
}
