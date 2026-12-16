package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.OrderCancelRequest;
import com.homeservice.dto.request.OrderCreateRequest;
import com.homeservice.dto.request.OrderRejectRequest;
import com.homeservice.dto.request.OrderRescheduleRequest;
import com.homeservice.dto.request.OrderStartRequest;
import com.homeservice.dto.response.CancelQuoteResponse;
import com.homeservice.dto.response.OrderResponse;
import com.homeservice.dto.response.RefundResponse;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.security.AuthUser;
import com.homeservice.service.RefundService;
import com.homeservice.service.ServiceOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 用户侧订单。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class ServiceOrderApiController {

    private final ServiceOrderService orderService;
    private final RefundService refundService;

    @GetMapping("/orders")
    public ApiResponse<PageResult<OrderResponse>> list(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) String side,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return ApiResponse.ok(orderService.listMine(user, side, status, keyword, page, pageSize));
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<OrderResponse> detail(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(orderService.getMine(user, id));
    }

    @PostMapping("/orders")
    public ApiResponse<OrderResponse> create(@AuthenticationPrincipal AuthUser user,
                                             @Valid @RequestBody OrderCreateRequest request) {
        return ApiResponse.ok(orderService.create(user, request));
    }

    @PostMapping("/orders/{id}/confirmation")
    public ApiResponse<OrderResponse> confirm(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(orderService.confirm(user, id));
    }

    @PostMapping("/orders/{id}/rejection")
    public ApiResponse<OrderResponse> reject(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                             @Valid @RequestBody OrderRejectRequest request) {
        return ApiResponse.ok(orderService.reject(user, id, request.reason()));
    }

    @GetMapping("/orders/{id}/cancellation-quote")
    public ApiResponse<CancelQuoteResponse> cancelQuote(@AuthenticationPrincipal AuthUser user,
                                                        @PathVariable Long id) {
        return ApiResponse.ok(orderService.quoteCancel(user, id));
    }

    @PostMapping("/orders/{id}/cancellations")
    public ApiResponse<OrderResponse> cancel(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                             @Valid @RequestBody(required = false) OrderCancelRequest request) {
        return ApiResponse.ok(orderService.cancel(user, id, request == null ? null : request.reason()));
    }

    /** 客户查看本人订单的退款记录（取消订单自动退款后可核对金额与状态）。 */
    @GetMapping("/orders/{id}/refunds")
    public ApiResponse<List<RefundResponse>> refunds(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(refundService.listForCustomer(user, id));
    }

    @PostMapping("/orders/{id}/completion")
    public ApiResponse<OrderResponse> complete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(orderService.complete(user, id));
    }

    /** 开始服务：必须上传 1-3 张现场照片，成功后订单进入「服务中」。 */
    @PostMapping("/orders/{id}/start")
    public ApiResponse<OrderResponse> start(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                            @Valid @RequestBody OrderStartRequest request) {
        return ApiResponse.ok(orderService.start(user, id, request.photos()));
    }

    @PatchMapping("/orders/{id}/service-time")
    public ApiResponse<OrderResponse> reschedule(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                 @Valid @RequestBody OrderRescheduleRequest request) {
        return ApiResponse.ok(orderService.reschedule(user, id, request.serviceStartAt()));
    }
}
