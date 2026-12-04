package com.homeservice.dto.request;

import jakarta.validation.constraints.NotNull;

/** 管理员更新服务人员认证状态。 */
public record StaffProfileUpdateRequest(
        @NotNull(message = "身份认证状态不能为空")
        Boolean identityVerified,

        @NotNull(message = "资质认证状态不能为空")
        Boolean qualificationVerified
) {
}
