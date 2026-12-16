package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.PlatformConfigUpdateRequest;
import com.homeservice.dto.response.PlatformConfigResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.PlatformConfigService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 平台参数中心：管理员可查看，持有 platform:config 的账号可修改。 */
@RestController
@RequestMapping("/api/v1/admin/platform-configs")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminPlatformConfigController {

    private final PlatformConfigService configService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<List<PlatformConfigResponse>> list() {
        return ApiResponse.ok(configService.list());
    }

    @PutMapping("/{key}")
    @PreAuthorize("hasAuthority('platform:config')")
    public ApiResponse<PlatformConfigResponse> update(@AuthenticationPrincipal AuthUser operator,
                                                      @PathVariable String key,
                                                      @Valid @RequestBody PlatformConfigUpdateRequest request) {
        return ApiResponse.ok(configService.update(key, request, operator));
    }
}
