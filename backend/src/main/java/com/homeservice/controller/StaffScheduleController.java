package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.StaffScheduleRequest;
import com.homeservice.dto.response.StaffScheduleResponse;
import com.homeservice.dto.response.StaffSlotResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.StaffScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

/** 服务人员排班（本人维护）与公开可约时段查询。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class StaffScheduleController {

    private final StaffScheduleService scheduleService;

    @GetMapping("/staff-schedules/me")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<List<StaffScheduleResponse>> listMine(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(scheduleService.listMine(user, from, to));
    }

    @PostMapping("/staff-schedules/me")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<StaffScheduleResponse> createMine(@AuthenticationPrincipal AuthUser user,
                                                         @Valid @RequestBody StaffScheduleRequest request) {
        return ApiResponse.ok(scheduleService.createMine(user, request));
    }

    @DeleteMapping("/staff-schedules/me/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<Void> deleteMine(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        scheduleService.deleteMine(user, id);
        return ApiResponse.ok();
    }

    /** 公开可约时段：客户下单前选择人员与时段；传入 itemId 时按项目时长过滤。 */
    @GetMapping("/staff/{id}/slots")
    public ApiResponse<List<StaffSlotResponse>> slots(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long itemId,
            @RequestParam(required = false, defaultValue = "1") Integer quantity) {
        return ApiResponse.ok(scheduleService.slots(id, date, itemId, quantity));
    }
}
