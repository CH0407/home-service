package com.homeservice.dto.response;

import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;

import java.util.List;

/** 当前用户信息，不含密码哈希。 */
public record UserMeResponse(
        Long id,
        String username,
        String nickname,
        String phone,
        UserRole role,
        String avatarUrl,
        UserStatus status,
        List<String> permissions
) {

    public static UserMeResponse from(SysUser user, List<String> permissions) {
        return new UserMeResponse(user.getId(), user.getUsername(), user.getNickname(), user.getPhone(),
                user.getRole(), user.getAvatarUrl(), user.getStatus(), permissions);
    }
}
