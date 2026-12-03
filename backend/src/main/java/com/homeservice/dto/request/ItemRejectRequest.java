package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 服务项目审核驳回请求：理由必填。 */
public record ItemRejectRequest(
        @NotBlank(message = "驳回理由不能为空")
        @Size(max = 200, message = "驳回理由长度不能超过 200")
        String reason
) {
}
