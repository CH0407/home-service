package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.RankingConfigUpdateRequest;
import com.homeservice.dto.request.StaffProfileUpdateRequest;
import com.homeservice.dto.request.StaffScoreUpdateRequest;
import com.homeservice.dto.response.RankingConfigResponse;
import com.homeservice.dto.response.ScoreHistoryResponse;
import com.homeservice.dto.response.StaffProfileResponse;
import com.homeservice.dto.response.StaffScoreResponse;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.security.AuthUser;
import com.homeservice.service.RankingConfigService;
import com.homeservice.service.StaffProfileService;
import com.homeservice.service.StaffScoreService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理端：服务人员认证、排名得分与排名参数。 */
@RestController
@RequestMapping("/api/v1/admin/ranking")
@Profile("!standalone")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminRankingController {

    private final StaffProfileService profileService;
    private final StaffScoreService scoreService;
    private final RankingConfigService configService;

    @GetMapping("/profiles")
    public ApiResponse<PageResult<StaffProfileResponse>> listProfiles(
            @RequestParam(required = false) Boolean identityVerified,
            @RequestParam(required = false) Boolean qualificationVerified,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(profileService.list(identityVerified, qualificationVerified,
                keyword, page, pageSize));
    }

    @GetMapping("/profiles/{userId}")
    public ApiResponse<StaffProfileResponse> getProfile(@PathVariable Long userId) {
        return ApiResponse.ok(profileService.get(userId));
    }

    @PutMapping("/profiles/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('ranking:manage')")
    public ApiResponse<StaffProfileResponse> updateProfile(@PathVariable Long userId,
                                                           @Valid @RequestBody StaffProfileUpdateRequest request,
                                                           @AuthenticationPrincipal AuthUser operator) {
        return ApiResponse.ok(profileService.update(userId, request, operator));
    }

    @GetMapping("/scores")
    public ApiResponse<PageResult<StaffScoreResponse>> listScores(
            @RequestParam(required = false) ScoreLevel level,
            @RequestParam(required = false) Boolean frozen,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(scoreService.list(level, frozen, keyword, page, pageSize));
    }

    @GetMapping("/scores/{userId}")
    public ApiResponse<StaffScoreResponse> getScore(@PathVariable Long userId) {
        return ApiResponse.ok(scoreService.get(userId));
    }

    @PutMapping("/scores/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') and hasAuthority('ranking:manage')")
    public ApiResponse<StaffScoreResponse> updateScore(@PathVariable Long userId,
                                                       @Valid @RequestBody StaffScoreUpdateRequest request,
                                                       @AuthenticationPrincipal AuthUser operator) {
        return ApiResponse.ok(scoreService.update(userId, request, operator));
    }

    @GetMapping("/scores/{userId}/history")
    public ApiResponse<PageResult<ScoreHistoryResponse>> scoreHistory(
            @PathVariable Long userId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(scoreService.history(userId, page, pageSize));
    }

    @GetMapping("/config")
    public ApiResponse<List<RankingConfigResponse>> listConfig() {
        return ApiResponse.ok(configService.list());
    }

    @PutMapping("/config/{key}")
    @PreAuthorize("hasAuthority('ranking:config')")
    public ApiResponse<RankingConfigResponse> updateConfig(@PathVariable String key,
                                                           @Valid @RequestBody RankingConfigUpdateRequest request,
                                                           @AuthenticationPrincipal AuthUser operator) {
        return ApiResponse.ok(configService.update(key, request, operator));
    }
}
