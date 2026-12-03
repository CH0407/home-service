package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.AdminAccountRequest;
import com.homeservice.dto.response.AdminAccountResponse;
import com.homeservice.dto.response.PermissionOptionResponse;
import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.SysUserPermission;
import com.homeservice.entity.SysUserPermissionId;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.security.PermissionCatalog;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 管理员账号管理与授权（仅超级管理员可调用）。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
public class AdminAccountService {

    private final SysUserRepository userRepository;
    private final SysPermissionRepository permissionRepository;
    private final SysUserPermissionRepository userPermissionRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public PageResult<AdminAccountResponse> list(String keyword, Integer page, Integer pageSize) {
        Page<SysUser> result = userRepository.searchByRole(UserRole.ADMIN, blankToNull(keyword),
                PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<AdminAccountResponse> records = result.getContent().stream()
                .map(user -> AdminAccountResponse.from(user,
                        userPermissionRepository.findPermissionCodesByUserId(user.getId())))
                .toList();
        return new PageResult<>(records, result.getTotalElements(), result.getNumber() + 1, result.getSize());
    }

    @Transactional
    public AdminAccountResponse create(AuthUser operator, AdminAccountRequest request) {
        String phone = request.phone().trim();
        String username = blankToNull(request.username());
        List<String> codes = validateCodes(request.permissionCodes());
        if (userRepository.existsByPhone(phone)) {
            throw new BizException(40002, "手机号已被注册", HttpStatus.CONFLICT);
        }
        if (username != null && userRepository.existsByUsername(username)) {
            throw new BizException(40001, "用户名已被注册", HttpStatus.CONFLICT);
        }

        SysUser admin = new SysUser();
        admin.setPhone(phone);
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(request.password()));
        admin.setNickname(request.nickname().trim());
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setSessionVersion(0L);
        try {
            admin = userRepository.saveAndFlush(admin);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(40003, "用户名或手机号已被注册", HttpStatus.CONFLICT);
        }

        replacePermissions(operator.id(), admin.getId(), codes);
        return AdminAccountResponse.from(admin,
                userPermissionRepository.findPermissionCodesByUserId(admin.getId()));
    }

    @Transactional
    public AdminAccountResponse updatePermissions(AuthUser operator, Long id, List<String> permissionCodes) {
        SysUser admin = userRepository.findById(id)
                .orElseThrow(() -> new BizException(40400, "账号不存在", HttpStatus.NOT_FOUND));
        if (admin.getRole() != UserRole.ADMIN) {
            throw new BizException(40006, "只能给管理员账号授权", HttpStatus.BAD_REQUEST);
        }
        List<String> codes = validateCodes(permissionCodes);
        replacePermissions(operator.id(), admin.getId(), codes);
        return AdminAccountResponse.from(admin,
                userPermissionRepository.findPermissionCodesByUserId(admin.getId()));
    }

    /** 可授予管理员的权限点选项，按 docs/04 的固定顺序返回。 */
    public List<PermissionOptionResponse> assignablePermissions() {
        Map<String, SysPermission> byCode = permissionRepository.findAllByOrderByIdAsc().stream()
                .collect(Collectors.toMap(SysPermission::getCode, Function.identity()));
        return PermissionCatalog.ADMIN_ASSIGNABLE_PERMISSION_CODES.stream()
                .map(byCode::get)
                .filter(permission -> permission != null)
                .map(PermissionOptionResponse::from)
                .toList();
    }

    /**
     * 只允许授予 docs/04 中管理员的 14 个运营权限；交易类与治理类一律拒绝。
     */
    private List<String> validateCodes(List<String> permissionCodes) {
        if (permissionCodes == null || permissionCodes.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> normalized = permissionCodes.stream()
                .filter(code -> code != null && !code.isBlank())
                .map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (String code : normalized) {
            if (!PermissionCatalog.ADMIN_ASSIGNABLE_PERMISSION_CODES.contains(code)) {
                throw new BizException(40005, "该权限点不可授予管理员: " + code, HttpStatus.BAD_REQUEST);
            }
        }
        return List.copyOf(normalized);
    }

    private void replacePermissions(Long grantedBy, Long userId, List<String> codes) {
        userPermissionRepository.deleteByIdUserId(userId);
        // 同一事务内先 delete 再 insert 同一复合主键，必须 flush 避免主键冲突
        userPermissionRepository.flush();
        for (String code : codes) {
            SysPermission permission = permissionRepository.findByCode(code)
                    .orElseThrow(() -> new BizException(40005, "权限点不存在: " + code));
            SysUserPermission grant = new SysUserPermission();
            grant.setId(new SysUserPermissionId(userId, permission.getId()));
            grant.setGrantedBy(grantedBy);
            userPermissionRepository.save(grant);
        }
        userPermissionRepository.flush();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
