package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.PaymentCallbackRequest;
import com.homeservice.dto.request.PaymentCreateRequest;
import com.homeservice.dto.response.PaymentResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 支付：发起、查询与渠道回调。 */
@RestController
@RequestMapping("/api/v1")
@Profile("!standalone")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/orders/{id}/payments")
    public ApiResponse<PaymentResponse> create(@AuthenticationPrincipal AuthUser user,
                                               @PathVariable Long id,
                                               @Valid @RequestBody PaymentCreateRequest request) {
        return ApiResponse.ok(paymentService.create(user, id, request));
    }

    @GetMapping("/orders/{id}/payments/{paymentId}")
    public ApiResponse<PaymentResponse> detail(@AuthenticationPrincipal AuthUser user,
                                               @PathVariable Long id,
                                               @PathVariable Long paymentId) {
        return ApiResponse.ok(paymentService.get(user, id, paymentId));
    }

    /** 第三方服务端回调：允许匿名访问，必须验签且幂等。 */
    @PostMapping("/payments/callback")
    public ApiResponse<PaymentResponse> callback(@Valid @RequestBody PaymentCallbackRequest request) {
        return ApiResponse.ok(paymentService.callback(request));
    }
}
