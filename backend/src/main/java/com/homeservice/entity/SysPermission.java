package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 权限字典（表 sys_permission）。
 *
 * <p>权限码格式为 {@code 模块:动作}，例如 {@code item:update}；
 * {@code type} 取值为 菜单 / 操作 / 数据，与 docs/03-数据库设计.md 一致。</p>
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sys_permission")
public class SysPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Column(name = "module", nullable = false, length = 30)
    private String module;

    /** 菜单 / 操作 / 数据。 */
    @Column(name = "type", nullable = false, length = 20)
    private String type;

    @Column(name = "description", length = 200)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
