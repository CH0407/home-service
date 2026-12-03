package com.homeservice.dto.response;

import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;

/** 当前用户信息，不含密码。 */
public record UserMeResponse(
        Long id,
        String username,
        String nickname,
        String phone,
        UserRole role,
        String avatarUrl,
        UserStatus status
) {

    public static UserMeResponse from(SysUser user) {
        return new UserMeResponse(user.getId(), user.getUsername(), user.getNickname(), user.getPhone(),
                user.getRole(), user.getAvatarUrl(), user.getStatus());
    }
}
