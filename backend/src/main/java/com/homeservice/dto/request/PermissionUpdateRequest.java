package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 覆盖式设置管理员权限点。 */
public record PermissionUpdateRequest(
        @NotNull(message = "permissionCodes 不能为空")
        List<@NotBlank(message = "权限点编码不能为空") String> permissionCodes
) {
}
