package com.jiazheng.homeservice.dto;

/**
 * 登录成功返回：Token 中携带用户 ID（sub）、角色与过期时间（exp）。
 */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        String expiresAt,
        Long userId,
        String username,
        String role
) {
}
