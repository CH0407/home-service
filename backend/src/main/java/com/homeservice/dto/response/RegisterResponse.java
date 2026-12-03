package com.homeservice.dto.response;

import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;

/** 注册成功响应，不包含密码哈希。 */
public record RegisterResponse(Long id, String username, String phone, String nickname, UserRole role) {

    public static RegisterResponse from(SysUser user) {
        return new RegisterResponse(user.getId(), user.getUsername(), user.getPhone(),
                user.getNickname(), user.getRole());
    }
}
