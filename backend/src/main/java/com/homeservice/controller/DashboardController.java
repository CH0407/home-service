package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.response.DashboardResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 工作台摘要。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class DashboardController {

    private final StatisticsService statisticsService;

    @GetMapping("/dashboard")
    public ApiResponse<DashboardResponse> dashboard(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(statisticsService.dashboard(user));
    }
}
