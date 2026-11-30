package com.jiazheng.homeservice.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 平台用户实体（登录 / 注册）
 */
@Getter
@Setter
@Entity
@Table(name = "sys_user")
public class User {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 登录用户名 */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度需为 3 - 20 个字符")
    @Column(nullable = false, unique = true, length = 20)
    private String username;

    /** 登录密码（数据库中保存 BCrypt 加密后的密文，禁止序列化到接口响应） */
    @JsonIgnore
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 64, message = "密码长度需为 6 - 64 个字符")
    @Column(nullable = false, length = 64)
    private String password;

    /** 昵称（展示用，可为空） */
    @Size(max = 50, message = "昵称长度不能超过 50 个字符")
    @Column(length = 50)
    private String nickname;

    /** 联系电话 */
    @Size(max = 20, message = "联系电话长度不能超过 20 个字符")
    @Column(length = 20)
    private String phone;

    /** 账号角色：USER 普通用户 / STAFF 认证服务人员 / ADMIN 管理员 / SUPER_ADMIN 超级管理员 */
    @Column(length = 20)
    private String role = "USER";

    /** 账号状态：正常 / 受限 / 拉黑 */
    @Column(length = 20, nullable = false)
    private String status = "正常";

    /** 会话版本号，用于强制下线 */
    @Column(name = "session_version", nullable = false)
    private long sessionVersion = 0L;

    /** 注册时间 */
    @Column(nullable = false)
    private LocalDateTime createdAt;
}
