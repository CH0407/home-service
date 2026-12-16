package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.ComplaintHandleRequest;
import com.homeservice.dto.response.ComplaintResponse;
import com.homeservice.entity.enums.ComplaintStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.ComplaintService;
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

/** 管理端投诉工单：筛选查看 + 填写解决方案与补偿方式。 */
@RestController
@RequestMapping("/api/v1/admin/complaints")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminComplaintController {

    private final ComplaintService complaintService;

    @GetMapping
    @PreAuthorize("hasAuthority('complaint:view')")
    public ApiResponse<PageResult<ComplaintResponse>> list(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(complaintService.listAll(status, page, pageSize));
    }

    @PostMapping("/{id}/handling")
    @PreAuthorize("hasAuthority('complaint:handle')")
    public ApiResponse<ComplaintResponse> handle(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                 @Valid @RequestBody ComplaintHandleRequest request) {
        return ApiResponse.ok(complaintService.handle(user, id, request));
    }
}
