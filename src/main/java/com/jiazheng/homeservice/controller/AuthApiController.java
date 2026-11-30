package com.jiazheng.homeservice.controller;

import com.jiazheng.homeservice.dto.ApiResponse;
import com.jiazheng.homeservice.dto.LoginRequest;
import com.jiazheng.homeservice.dto.LoginResponse;
import com.jiazheng.homeservice.dto.RegisterRequest;
import com.jiazheng.homeservice.dto.RegisterResponse;
import com.jiazheng.homeservice.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 注册 / 登录 JSON API。
 *
 * <p>页面登录/注册仍由 {@link AuthController} 使用 Session 处理，本控制器只新增 API，
 * 不读写 Session。</p>
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthApiController {

    private final AuthService authService;

    public AuthApiController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 注册账号。请求体不包含角色，注册结果固定为 USER。
     */
    @PostMapping("/accounts")
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success(authService.register(request));
    }

    /**
     * 登录并签发 Token；account 支持用户名或手机号。
     */
    @PostMapping("/tokens")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }
}
