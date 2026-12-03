package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;

/** 服务项目上下架请求。 */
public record ItemStatusRequest(
        @NotBlank(message = "状态不能为空")
        String status
) {
}
