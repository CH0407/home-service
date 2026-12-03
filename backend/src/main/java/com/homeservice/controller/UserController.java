package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.response.UserMeResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 当前用户接口。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class UserController {

    private final AuthService authService;

    @GetMapping("/users/me")
    public ApiResponse<UserMeResponse> me(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(authService.me(user.id()));
    }
}
