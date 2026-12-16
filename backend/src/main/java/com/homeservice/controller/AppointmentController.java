package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.AppointmentConvertRequest;
import com.homeservice.dto.request.AppointmentRequest;
import com.homeservice.dto.response.AppointmentConvertResponse;
import com.homeservice.dto.response.AppointmentResponse;
import com.homeservice.entity.enums.AppointmentStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.AppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** 用户侧预约单。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping("/appointments")
    public ApiResponse<PageResult<AppointmentResponse>> list(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate serviceDate,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(appointmentService.listMine(user.id(), status, serviceDate, keyword, page, pageSize));
    }

    @GetMapping("/appointments/{id}")
    public ApiResponse<AppointmentResponse> detail(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(appointmentService.getMine(user.id(), id));
    }

    @PostMapping("/appointments")
    public ApiResponse<AppointmentResponse> create(@AuthenticationPrincipal AuthUser user,
                                                   @Valid @RequestBody AppointmentRequest request) {
        return ApiResponse.ok(appointmentService.create(user.id(), request));
    }

    @PutMapping("/appointments/{id}")
    public ApiResponse<AppointmentResponse> update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                   @Valid @RequestBody AppointmentRequest request) {
        return ApiResponse.ok(appointmentService.update(user.id(), id, request));
    }

    @DeleteMapping("/appointments/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        appointmentService.delete(user.id(), id);
        return ApiResponse.ok();
    }

    /** 预约转订单：可补选项目、可选指派人员，提交后按正常下单规则校验。 */
    @PostMapping("/appointments/{id}/convert")
    public ApiResponse<AppointmentConvertResponse> convert(@AuthenticationPrincipal AuthUser user,
                                                           @PathVariable Long id,
                                                           @Valid @RequestBody AppointmentConvertRequest request) {
        return ApiResponse.ok(appointmentService.convert(user, id, request));
    }
}
