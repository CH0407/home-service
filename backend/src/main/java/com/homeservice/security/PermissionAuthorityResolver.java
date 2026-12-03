package com.homeservice.security;

import com.homeservice.entity.SysPermission;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 请求级权限点解析：把角色对应的权限点编码交给 JwtAuthenticationFilter 装入 SecurityContext。
 *
 * <ul>
 *     <li>超级管理员：全部权限点，排除交易类；</li>
 *     <li>管理员：{@code sys_user_permission} 中逐项授予的权限；</li>
 *     <li>用户/服务人员：不授予权限点，由角色 + 数据归属控制。</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class PermissionAuthorityResolver {

    private final SysPermissionRepository permissionRepository;
    private final SysUserPermissionRepository userPermissionRepository;

    public List<String> resolve(UserRole role, Long userId) {
        if (role == UserRole.SUPER_ADMIN) {
            return permissionRepository.findAllByOrderByIdAsc().stream()
                    .map(SysPermission::getCode)
                    .filter(code -> !PermissionCatalog.TRANSACTION_PERMISSION_CODES.contains(code))
                    .toList();
        }
        if (role == UserRole.ADMIN) {
            return userPermissionRepository.findPermissionCodesByUserId(userId);
        }
        return List.of();
    }
}
