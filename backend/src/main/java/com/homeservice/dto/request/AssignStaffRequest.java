package com.homeservice.dto.request;

import jakarta.validation.constraints.NotNull;

/** 改派请求。 */
public record AssignStaffRequest(
        @NotNull(message = "服务人员不能为空")
        Long staffId
) {
}
