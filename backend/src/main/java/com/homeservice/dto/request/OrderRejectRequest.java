package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 拒绝订单请求。 */
public record OrderRejectRequest(
        @NotBlank(message = "拒绝理由不能为空")
        @Size(max = 200, message = "拒绝理由长度不能超过 200")
        String reason
) {
}
