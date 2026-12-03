package com.homeservice.dto.request;

import com.homeservice.entity.enums.PaymentStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 支付渠道回调请求（必须验签且幂等）。 */
public record PaymentCallbackRequest(
        @NotBlank(message = "支付单号不能为空")
        String paymentNo,

        @NotBlank(message = "渠道交易号不能为空")
        String externalTradeNo,

        @NotNull(message = "支付金额不能为空")
        @Min(value = 1, message = "支付金额必须大于 0")
        Long amountFen,

        @NotNull(message = "支付状态不能为空")
        PaymentStatus status,

        @NotBlank(message = "签名不能为空")
        String sign
) {
}
