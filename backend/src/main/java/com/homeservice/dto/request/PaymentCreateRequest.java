package com.homeservice.dto.request;

import com.homeservice.entity.enums.PaymentChannel;
import jakarta.validation.constraints.NotNull;

/** 发起支付请求。 */
public record PaymentCreateRequest(
        @NotNull(message = "支付渠道不能为空")
        PaymentChannel channel
) {
}
