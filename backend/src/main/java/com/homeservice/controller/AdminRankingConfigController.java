package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.RankingWeightsRequest;
import com.homeservice.dto.response.RankingConfigResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.RankingConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 服务人员排名权重配置。
 *
 * <p>查看：管理员与超级管理员；修改：仅持有 {@code ranking:config} 的超级管理员。</p>
 */
@RestController
@RequestMapping("/api/v1/admin/ranking-config")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminRankingConfigController {

    private final RankingConfigService configService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<List<RankingConfigResponse>> list() {
        return ApiResponse.ok(configService.list());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('ranking:config')")
    public ApiResponse<List<RankingConfigResponse>> update(@Valid @RequestBody RankingWeightsRequest request,
                                                           @AuthenticationPrincipal AuthUser operator) {
        return ApiResponse.ok(configService.updateWeights(request, operator));
    }
}
