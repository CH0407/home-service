package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.response.MyScoreResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.StaffScoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 服务人员本人信用分：总分、五维度得分与改进建议。 */
@RestController
@RequestMapping("/api/v1/me")
@Profile("!standalone")
@RequiredArgsConstructor
public class MeScoreController {

    private final StaffScoreService scoreService;

    @GetMapping("/score")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<MyScoreResponse> score(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(scoreService.myScore(user));
    }
}
