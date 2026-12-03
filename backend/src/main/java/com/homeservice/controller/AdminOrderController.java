package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.AssignStaffRequest;
import com.homeservice.dto.request.RefundCreateRequest;
import com.homeservice.dto.response.AdminOrderDetailResponse;
import com.homeservice.dto.response.OrderResponse;
import com.homeservice.dto.response.RefundResponse;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.PaymentService;
import com.homeservice.service.ServiceOrderService;
import com.homeservice.service.RefundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** 管理端订单与退款。 */
@RestController
@RequestMapping("/api/v1/admin")
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminOrderController {

    private final ServiceOrderService orderService;
    private final RefundService refundService;
    private final PaymentService paymentService;

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('order:view_all')")
    public ApiResponse<PageResult<OrderResponse>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(orderService.listAll(status, keyword,
                startDate == null ? null : startDate.atStartOfDay(),
                endDate == null ? null : endDate.plusDays(1).atStartOfDay(),
                page, pageSize));
    }

    @GetMapping("/orders/{id}")
    @PreAuthorize("hasAuthority('order:view_all')")
    public ApiResponse<AdminOrderDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(new AdminOrderDetailResponse(
                orderService.getAdmin(id),
                paymentService.listByOrder(id),
                refundService.list(id)));
    }

    @PatchMapping("/orders/{id}/assignee")
    @PreAuthorize("hasAuthority('order:assign')")
    public ApiResponse<OrderResponse> reassign(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                               @Valid @RequestBody AssignStaffRequest request) {
        return ApiResponse.ok(orderService.reassign(user, id, request.staffId()));
    }

    @DeleteMapping("/orders/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        orderService.deleteAdmin(user, id);
        return ApiResponse.ok();
    }

    @GetMapping("/orders/{id}/refunds")
    @PreAuthorize("hasAuthority('refund:view')")
    public ApiResponse<List<RefundResponse>> listRefunds(@PathVariable Long id) {
        return ApiResponse.ok(refundService.list(id));
    }

    @PostMapping("/orders/{id}/refunds")
    @PreAuthorize("hasAuthority('refund:create')")
    public ApiResponse<RefundResponse> createRefund(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                    @Valid @RequestBody RefundCreateRequest request) {
        return ApiResponse.ok(refundService.create(user, id, request));
    }
}
