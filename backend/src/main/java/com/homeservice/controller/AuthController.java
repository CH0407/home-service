package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.LoginRequest;
import com.homeservice.dto.request.RegisterRequest;
import com.homeservice.dto.response.LoginResponse;
import com.homeservice.dto.response.RegisterResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 认证接口。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/auth/accounts")
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping("/auth/tokens")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @DeleteMapping("/auth/tokens/current")
    public ApiResponse<Void> logout(@AuthenticationPrincipal AuthUser user) {
        authService.logout(user);
        return ApiResponse.ok();
    }
}
