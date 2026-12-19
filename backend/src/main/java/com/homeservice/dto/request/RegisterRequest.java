package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 注册请求：手机号（学号）作为登录凭证。 */
public record RegisterRequest(
        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确，需为 11 位数字")
        String phone,

        @Size(max = 50, message = "用户名长度不能超过 50")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 64, message = "密码长度需在 8-64 位之间")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$",
                message = "密码至少 8 位且需同时包含字母和数字")
        String password,

        @NotBlank(message = "昵称不能为空")
        @Size(min = 2, max = 20, message = "昵称长度需在 2-20 个字符之间")
        String nickname,

        @NotBlank(message = "手机号验证码不能为空")
        @Pattern(regexp = "^\\d{6}$", message = "手机号验证码必须为 6 位数字")
        String verificationCode
) {
}
