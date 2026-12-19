package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.LoginRequest;
import com.homeservice.dto.request.RegisterRequest;
import com.homeservice.dto.request.PhoneCodeRequest;
import com.homeservice.dto.response.PhoneCodeResponse;
import com.homeservice.dto.response.LoginResponse;
import com.homeservice.dto.response.RegisterResponse;
import com.homeservice.dto.response.UserMeResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。
 *
 * <p>同时提供 {@code /api/auth/**} 与 RULES 约定的 {@code /api/v1/auth/**} 两组路径；
 * 旧的 accounts/tokens 路径保留兼容，前端无需改动。</p>
 */
@RestController
@RequestMapping("/api")
@Profile("!standalone")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final com.homeservice.service.PhoneVerificationService phoneVerificationService;

    @PostMapping("/v1/auth/phone-codes")
    public ApiResponse<PhoneCodeResponse> sendPhoneCode(@Valid @RequestBody PhoneCodeRequest request) {
        return ApiResponse.ok(phoneVerificationService.send(request));
    }

    @PostMapping({"/auth/register", "/v1/auth/register", "/v1/auth/accounts"})
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping({"/auth/login", "/v1/auth/login", "/v1/auth/tokens"})
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @GetMapping({"/auth/me", "/v1/auth/me"})
    public ApiResponse<UserMeResponse> me(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(authService.me(user.id()));
    }

    @DeleteMapping("/v1/auth/tokens/current")
    public ApiResponse<Void> logout(@AuthenticationPrincipal AuthUser user) {
        authService.logout(user);
        return ApiResponse.ok();
    }
}
