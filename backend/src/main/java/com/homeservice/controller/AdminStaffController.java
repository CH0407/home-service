package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.StaffRequest;
import com.homeservice.dto.response.StaffResponse;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.service.StaffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 管理端服务人员。 */
@RestController
@RequestMapping("/api/v1/admin")
@Profile("!standalone")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('staff:manage')")
public class AdminStaffController {

    private final StaffService staffService;

    @GetMapping("/staff")
    public ApiResponse<PageResult<StaffResponse>> list(
            @RequestParam(required = false) StaffStatus status,
            @RequestParam(required = false) String serviceType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(staffService.listAdmin(status, serviceType, keyword, page, pageSize));
    }

    @GetMapping("/staff/{id}")
    public ApiResponse<StaffResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(staffService.getAny(id));
    }

    @PostMapping("/staff")
    public ApiResponse<StaffResponse> create(@Valid @RequestBody StaffRequest request) {
        return ApiResponse.ok(staffService.create(request));
    }

    @PutMapping("/staff/{id}")
    public ApiResponse<StaffResponse> update(@PathVariable Long id,
                                             @Valid @RequestBody StaffRequest request) {
        return ApiResponse.ok(staffService.update(id, request));
    }

    @DeleteMapping("/staff/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        staffService.delete(id);
        return ApiResponse.ok();
    }
}
