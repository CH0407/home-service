package com.homeservice.entity;

import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 账号（表 sys_user）。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sys_user")
public class SysUser extends BaseEntity {

    /** 手机号，登录凭证。 */
    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    /** 兼容旧账号的登录名，可空。 */
    @Column(name = "username", length = 50)
    private String username;

    /** 仅存 BCrypt 哈希，禁止明文。 */
    @Column(name = "password", nullable = false, length = 100)
    private String password;

    @Column(name = "nickname", length = 50)
    private String nickname;

    @Column(name = "avatar_url", length = 255)
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private UserRole role = UserRole.USER;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    /** 强制下线版本号（GV-04）。 */
    @Column(name = "session_version", nullable = false)
    private Long sessionVersion = 0L;

    /** 连续登录失败次数，达到阈值后锁定账号。 */
    @Column(name = "login_fail_count", nullable = false)
    private Integer loginFailCount = 0;

    /** 登录锁定截止时间，空表示未锁定。 */
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;
}
