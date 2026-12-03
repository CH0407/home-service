package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.AdminAccountRequest;
import com.homeservice.dto.request.PermissionUpdateRequest;
import com.homeservice.dto.response.AdminAccountResponse;
import com.homeservice.dto.response.PermissionOptionResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.AdminAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理端账号管理与授权，仅超级管理员可用。 */
@RestController
@RequestMapping("/api/v1/admin")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminAccountService accountService;

    @GetMapping("/accounts")
    @PreAuthorize("hasAuthority('account:view_all')")
    public ApiResponse<PageResult<AdminAccountResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(accountService.list(keyword, page, pageSize));
    }

    @PostMapping("/accounts")
    @PreAuthorize("hasAuthority('account:create_admin')")
    public ApiResponse<AdminAccountResponse> create(@AuthenticationPrincipal AuthUser user,
                                                    @Valid @RequestBody AdminAccountRequest request) {
        return ApiResponse.ok(accountService.create(user, request));
    }

    @PutMapping("/accounts/{id}/permissions")
    @PreAuthorize("hasAuthority('account:grant_permission')")
    public ApiResponse<AdminAccountResponse> updatePermissions(@AuthenticationPrincipal AuthUser user,
                                                               @PathVariable Long id,
                                                               @Valid @RequestBody PermissionUpdateRequest request) {
        return ApiResponse.ok(accountService.updatePermissions(user, id, request.permissionCodes()));
    }

    /** 授权面板使用的可选权限点。 */
    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('account:grant_permission')")
    public ApiResponse<List<PermissionOptionResponse>> assignablePermissions() {
        return ApiResponse.ok(accountService.assignablePermissions());
    }
}
