package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.response.MyRankingResponse;
import com.homeservice.dto.response.ScoreHistoryResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.StaffProfileService;
import com.homeservice.service.StaffScoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 服务人员查看自己的认证档案与排名得分。 */
@RestController
@RequestMapping("/api/v1/staff-ranking")
@Profile("!standalone")
@RequiredArgsConstructor
public class StaffRankingController {

    private final StaffProfileService profileService;
    private final StaffScoreService scoreService;

    @GetMapping("/me")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<MyRankingResponse> me(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(new MyRankingResponse(profileService.getMine(user), scoreService.getMine(user)));
    }

    @GetMapping("/me/history")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<PageResult<ScoreHistoryResponse>> history(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(scoreService.historyMine(user, page, pageSize));
    }
}
