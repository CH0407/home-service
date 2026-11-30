package com.jiazheng.homeservice.dto;

/**
 * 注册成功返回，不包含密码或密码哈希。
 */
public record RegisterResponse(Long id, String username, String nickname, String role) {
}
