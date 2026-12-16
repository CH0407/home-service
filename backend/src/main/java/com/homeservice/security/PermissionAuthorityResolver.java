package com.homeservice.security;

import com.homeservice.entity.SysPermission;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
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

    /**
     * standalone profile 不加载 JPA，仓储不存在；用 ObjectProvider 延迟获取，
     * 避免无数据库模式下应用启动失败。
     */
    private final ObjectProvider<SysPermissionRepository> permissionRepository;
    private final ObjectProvider<SysUserPermissionRepository> userPermissionRepository;

    public List<String> resolve(UserRole role, Long userId) {
        if (role == UserRole.SUPER_ADMIN) {
            SysPermissionRepository repository = permissionRepository.getIfAvailable();
            if (repository == null) {
                return List.of();
            }
            return repository.findAllByOrderByIdAsc().stream()
                    .map(SysPermission::getCode)
                    .filter(code -> !PermissionCatalog.TRANSACTION_PERMISSION_CODES.contains(code))
                    .toList();
        }
        if (role == UserRole.ADMIN) {
            SysUserPermissionRepository repository = userPermissionRepository.getIfAvailable();
            return repository == null ? List.of() : repository.findPermissionCodesByUserId(userId);
        }
        return List.of();
    }
}
