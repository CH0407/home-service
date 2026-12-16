package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.response.StaffResponse;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.service.StaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 公开服务人员。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;

    @GetMapping("/staff")
    public ApiResponse<PageResult<StaffResponse>> list(
            @RequestParam(required = false) StaffStatus status,
            @RequestParam(required = false) String serviceType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(staffService.listPublic(status, serviceType, keyword, sort, page, pageSize));
    }

    @GetMapping("/staff/{id}")
    public ApiResponse<StaffResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(staffService.getPublic(id));
    }
}
