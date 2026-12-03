package com.homeservice.security;

import com.homeservice.entity.enums.UserRole;

import java.time.Instant;

/**
 * JWT 解析后的登录主体，作为 Authentication 的 principal。
 */
public record AuthUser(Long id, String username, UserRole role, String jti, Instant expiresAt) {
}
