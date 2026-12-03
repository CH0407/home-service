package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 账号与权限的授权关系（表 sys_user_permission）。
 *
 * <p>按 docs/04-权限.md：仅管理员逐项授权，超级管理员按角色拥有全部权限
 * （交易类除外），用户与服务人员不写本表。</p>
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sys_user_permission")
public class SysUserPermission {

    @EmbeddedId
    private SysUserPermissionId id;

    /** 授权人（超级管理员账号 ID）。 */
    @Column(name = "granted_by")
    private Long grantedBy;

    @Column(name = "granted_at", nullable = false)
    private LocalDateTime grantedAt;

    @PrePersist
    void onCreate() {
        if (grantedAt == null) {
            grantedAt = LocalDateTime.now();
        }
    }
}
