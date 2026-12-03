package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.response.AuditLogResponse;
import com.homeservice.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 审计日志（仅超级管理员，权限由 SecurityConfig 控制）。 */
@RestController
@RequestMapping("/api/v1/admin")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAuthority('audit:view')")
    public ApiResponse<PageResult<AuditLogResponse>> list(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) Long targetId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(auditLogService.list(module, targetType, targetId, keyword, page, pageSize));
    }

    @GetMapping("/audit-logs/{id}")
    @PreAuthorize("hasAuthority('audit:view')")
    public ApiResponse<AuditLogResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(auditLogService.detail(id));
    }
}
