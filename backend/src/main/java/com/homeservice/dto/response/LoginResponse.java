package com.homeservice.dto.response;

import com.homeservice.entity.enums.UserRole;

import java.util.List;

/** 登录成功响应，字段与前端 auth store 对齐；permissions 为权限点编码列表。 */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        String expiresAt,
        Long userId,
        String username,
        String nickname,
        UserRole role,
        List<String> permissions
) {
}
