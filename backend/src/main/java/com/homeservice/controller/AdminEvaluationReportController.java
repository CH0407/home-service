package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.ReportHandleRequest;
import com.homeservice.dto.response.EvaluationReportResponse;
import com.homeservice.entity.enums.ReportStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.EvaluationReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 评价举报处理（管理端）。
 *
 * <p>对应 docs/04 新增权限点 evaluation:report_handle（管理）。</p>
 */
@RestController
@RequestMapping("/api/v1/admin/evaluation-reports")
@Profile("!standalone")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('evaluation:report_handle')")
public class AdminEvaluationReportController {

    private final EvaluationReportService reportService;

    @GetMapping
    public ApiResponse<PageResult<EvaluationReportResponse>> list(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(reportService.list(status, page, pageSize));
    }

    @PostMapping("/{id}/result")
    public ApiResponse<EvaluationReportResponse> handle(@PathVariable Long id,
                                                        @Valid @RequestBody ReportHandleRequest request,
                                                        @AuthenticationPrincipal AuthUser operator) {
        return ApiResponse.ok(reportService.handle(operator, id, request));
    }
}
