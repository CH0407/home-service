package com.homeservice.dto.request;

import jakarta.validation.constraints.Size;

/** 取消订单请求。 */
public record OrderCancelRequest(
        @Size(max = 200, message = "取消原因长度不能超过 200")
        String reason
) {
}
