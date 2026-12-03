package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.StaffApplicationRequest;
import com.homeservice.dto.response.MyApplicationResponse;
import com.homeservice.dto.response.StaffApplicationResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.StaffApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 用户侧入驻申请。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class StaffApplicationController {

    private final StaffApplicationService applicationService;

    @PostMapping("/staff-applications")
    public ApiResponse<StaffApplicationResponse> submit(@AuthenticationPrincipal AuthUser user,
                                                        @Valid @RequestBody StaffApplicationRequest request) {
        return ApiResponse.ok(applicationService.submit(user.id(), request));
    }

    @GetMapping("/staff-applications/me")
    public ApiResponse<MyApplicationResponse> me(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(applicationService.mine(user.id()));
    }
}
