package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.ReportCreateRequest;
import com.homeservice.dto.response.EvaluationReportResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.EvaluationReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 评价举报（服务人员侧）。
 *
 * <p>路径沿用 docs/05「资源 + 子动作」风格，对应 docs/04 新增权限点 evaluation:report（业务）。</p>
 */
@RestController
@RequestMapping("/api/v1/evaluations")
@Profile("!standalone")
@RequiredArgsConstructor
public class EvaluationReportController {

    private final EvaluationReportService reportService;

    @PostMapping("/{id}/reports")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<EvaluationReportResponse> submit(@PathVariable Long id,
                                                        @Valid @RequestBody ReportCreateRequest request,
                                                        @AuthenticationPrincipal AuthUser operator) {
        return ApiResponse.ok(reportService.submit(operator, id, request));
    }
}
