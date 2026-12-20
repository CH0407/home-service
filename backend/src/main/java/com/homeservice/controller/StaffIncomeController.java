package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.StaffIncomePayoutRequest;
import com.homeservice.common.PageResult;
import com.homeservice.dto.response.StaffIncomeResponse;
import com.homeservice.dto.response.StaffIncomeSummary;
import com.homeservice.entity.enums.IncomeStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.StaffIncomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** 服务人员收入明细：本人查询 + 管理端查询。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class StaffIncomeController {

    private final StaffIncomeService incomeService;

    @GetMapping("/me/incomes")
    @PreAuthorize("hasRole('STAFF')")
    public ApiResponse<PageResult<StaffIncomeResponse>> mine(@AuthenticationPrincipal AuthUser user,
                                                             @RequestParam(required = false) Integer page,
                                                             @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(incomeService.listMine(user, page, pageSize));
    }

    @GetMapping("/admin/staff-incomes/summary")
    @PreAuthorize("hasAuthority('settlement:view')")
    public ApiResponse<StaffIncomeSummary> summary(
            @RequestParam(required = false) Long staffId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate settleDate,
            @RequestParam(required = false) IncomeStatus status) {
        return ApiResponse.ok(incomeService.summary(staffId, settleDate, status));
    }

    @GetMapping("/admin/staff-incomes")
    @PreAuthorize("hasAuthority('settlement:view')")
    public ApiResponse<PageResult<StaffIncomeResponse>> list(
            @RequestParam(required = false) Long staffId,
            @RequestParam(required = false) IncomeStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(incomeService.list(staffId, status, page, pageSize));
    }

    @PostMapping("/admin/staff-incomes/{id}/payout")
    @PreAuthorize("hasAuthority('settlement:payout')")
    public ApiResponse<StaffIncomeResponse> payout(@AuthenticationPrincipal AuthUser user,
                                                   @PathVariable Long id,
                                                   @Valid @RequestBody StaffIncomePayoutRequest request) {
        return ApiResponse.ok(incomeService.markPaid(user, id, request));
    }
}
