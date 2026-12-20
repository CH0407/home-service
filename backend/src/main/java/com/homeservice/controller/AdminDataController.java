package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.response.DataDatasetResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.DataCenterService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 管理端数据查看与导出。
 *
 * <p>角色级权限：仅 ADMIN / SUPER_ADMIN 可访问，普通用户与 STAFF 一律拒绝；
 * 数据导出会写入审计日志。</p>
 */
@RestController
@RequestMapping("/api/v1/admin/data")
@Profile("!standalone")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminDataController {

    private final DataCenterService dataCenterService;

    @GetMapping("/datasets")
    public ApiResponse<List<DataDatasetResponse>> datasets() {
        return ApiResponse.ok(dataCenterService.listDatasets());
    }

    @GetMapping("/{dataset}/rows")
    public ApiResponse<PageResult<Map<String, Object>>> rows(
            @PathVariable String dataset,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        return ApiResponse.ok(dataCenterService.queryRows(
                dataset, keyword, status, startDate, endDate, page, pageSize, sortBy, sortOrder));
    }

    @GetMapping("/{dataset}/export")
    public void export(
            @PathVariable String dataset,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) String columns,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder,
            @AuthenticationPrincipal AuthUser operator,
            HttpServletResponse response) throws IOException {
        DataCenterService.ExportPlan plan = dataCenterService.prepareExport(
                dataset, format, columns, keyword, status, startDate, endDate, sortBy, sortOrder, operator);

        response.setStatus(HttpStatus.OK.value());
        response.setContentType(plan.contentType());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(plan));
        response.setHeader("X-Export-Count", String.valueOf(plan.rowCount()));
        response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                HttpHeaders.CONTENT_DISPOSITION + ", X-Export-Count");
        dataCenterService.writeExport(plan, response.getOutputStream());
    }

    private String contentDisposition(DataCenterService.ExportPlan plan) {
        String encoded = URLEncoder.encode(plan.fileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return "attachment; filename=\"" + plan.asciiFileName() + "\"; filename*=UTF-8''" + encoded;
    }
}
