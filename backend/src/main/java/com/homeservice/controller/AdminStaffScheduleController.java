package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.StaffScheduleRequest;
import com.homeservice.dto.response.StaffScheduleResponse;
import com.homeservice.service.StaffScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** 管理端：维护指定服务人员的排班。 */
@RestController
@RequestMapping("/api/v1/admin")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminStaffScheduleController {

    private final StaffScheduleService scheduleService;

    @GetMapping("/staff/{staffId}/schedules")
    @PreAuthorize("hasAuthority('staff:manage')")
    public ApiResponse<List<StaffScheduleResponse>> list(
            @PathVariable Long staffId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(scheduleService.listForStaff(staffId, from, to));
    }

    @PostMapping("/staff/{staffId}/schedules")
    @PreAuthorize("hasAuthority('staff:manage')")
    public ApiResponse<StaffScheduleResponse> create(@PathVariable Long staffId,
                                                     @Valid @RequestBody StaffScheduleRequest request) {
        return ApiResponse.ok(scheduleService.createForStaff(staffId, request));
    }

    @DeleteMapping("/staff/schedules/{id}")
    @PreAuthorize("hasAuthority('staff:manage')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        scheduleService.deleteForStaff(id);
        return ApiResponse.ok();
    }
}
