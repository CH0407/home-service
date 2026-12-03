package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.BatchReviewRequest;
import com.homeservice.dto.request.ReviewRequest;
import com.homeservice.dto.response.BatchResultResponse;
import com.homeservice.dto.response.StaffApplicationResponse;
import com.homeservice.entity.enums.ApplicationStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.StaffApplicationService;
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

/** 管理端入驻审核。 */
@RestController
@RequestMapping("/api/v1/admin")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminStaffApplicationController {

    private final StaffApplicationService applicationService;

    @GetMapping("/staff-applications")
    @PreAuthorize("hasAuthority('staff_application:view')")
    public ApiResponse<PageResult<StaffApplicationResponse>> list(
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) String serviceType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(applicationService.listAdmin(status, serviceType, keyword, page, pageSize));
    }

    @GetMapping("/staff-applications/{id}")
    @PreAuthorize("hasAuthority('staff_application:view')")
    public ApiResponse<StaffApplicationResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(applicationService.detail(id));
    }

    @PostMapping("/staff-applications/{id}/approval")
    @PreAuthorize("hasAuthority('staff_application:review')")
    public ApiResponse<StaffApplicationResponse> approve(@AuthenticationPrincipal AuthUser user,
                                                         @PathVariable Long id,
                                                         @Valid @RequestBody(required = false) ReviewRequest request) {
        return ApiResponse.ok(applicationService.approve(user, id, request == null ? null : request.note()));
    }

    @PostMapping("/staff-applications/{id}/rejection")
    @PreAuthorize("hasAuthority('staff_application:review')")
    public ApiResponse<StaffApplicationResponse> reject(@AuthenticationPrincipal AuthUser user,
                                                        @PathVariable Long id,
                                                        @Valid @RequestBody(required = false) ReviewRequest request) {
        return ApiResponse.ok(applicationService.reject(user, id, request == null ? null : request.note()));
    }

    @PostMapping("/staff-applications/batch-approval")
    @PreAuthorize("hasAuthority('staff_application:review')")
    public ApiResponse<BatchResultResponse> batchApprove(@AuthenticationPrincipal AuthUser user,
                                                         @Valid @RequestBody BatchReviewRequest request) {
        return ApiResponse.ok(applicationService.batchApprove(user, request.ids(), request.note()));
    }

    @PostMapping("/staff-applications/batch-rejection")
    @PreAuthorize("hasAuthority('staff_application:review')")
    public ApiResponse<BatchResultResponse> batchReject(@AuthenticationPrincipal AuthUser user,
                                                        @Valid @RequestBody BatchReviewRequest request) {
        return ApiResponse.ok(applicationService.batchReject(user, request.ids(), request.note()));
    }
}
