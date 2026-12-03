package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;

/** 登录请求：account 支持手机号或用户名。 */
public record LoginRequest(
        @NotBlank(message = "账号不能为空")
        String account,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
