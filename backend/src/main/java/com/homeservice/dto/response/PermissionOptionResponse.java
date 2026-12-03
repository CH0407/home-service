package com.homeservice.dto.response;

import com.homeservice.entity.SysPermission;

/** 可授予管理员的权限点选项。 */
public record PermissionOptionResponse(Long id, String code, String name, String module, String type) {

    public static PermissionOptionResponse from(SysPermission permission) {
        return new PermissionOptionResponse(permission.getId(), permission.getCode(),
                permission.getName(), permission.getModule(), permission.getType());
    }
}
