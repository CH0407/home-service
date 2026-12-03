package com.homeservice.dto.response;

import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;

import java.time.LocalDateTime;
import java.util.List;

/** 管理员账号概览，含已授权限点；不含密码哈希。 */
public record AdminAccountResponse(
        Long id,
        String username,
        String phone,
        String nickname,
        UserRole role,
        UserStatus status,
        List<String> permissions,
        LocalDateTime createdAt
) {

    public static AdminAccountResponse from(SysUser user, List<String> permissions) {
        return new AdminAccountResponse(user.getId(), user.getUsername(), user.getPhone(),
                user.getNickname(), user.getRole(), user.getStatus(), permissions, user.getCreatedAt());
    }
}
