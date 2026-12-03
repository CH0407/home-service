package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.AdminAccountRequest;
import com.homeservice.dto.response.AdminAccountResponse;
import com.homeservice.dto.response.PermissionOptionResponse;
import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.SysUserPermission;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.AuthUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 管理员账号管理与授权单元测试。 */
@ExtendWith(MockitoExtension.class)
class AdminAccountServiceTest {

    private static final String PHONE = "13900000002";
    private static final String RAW_PASSWORD = "Abc12345";
    private static final Long ADMIN_ID = 10L;
    private static final Long OPERATOR_ID = 99L;

    @Mock
    private SysUserRepository userRepository;

    @Mock
    private SysPermissionRepository permissionRepository;

    @Mock
    private SysUserPermissionRepository userPermissionRepository;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @InjectMocks
    private AdminAccountService accountService;

    private final AuthUser operator = new AuthUser(OPERATOR_ID, "root01", UserRole.SUPER_ADMIN,
            "jti-1", Instant.now());

    @Test
    @DisplayName("创建管理员：ADMIN + ACTIVE，密码 BCrypt，按请求授予权限")
    void create_shouldPersistAdminWithHashedPasswordAndGrants() {
        when(userRepository.existsByPhone(PHONE)).thenReturn(false);
        when(userRepository.saveAndFlush(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(ADMIN_ID);
            return user;
        });
        when(permissionRepository.findByCode("item:update"))
                .thenReturn(Optional.of(permission(1L, "item:update")));
        when(permissionRepository.findByCode("order:view_all"))
                .thenReturn(Optional.of(permission(2L, "order:view_all")));
        when(userPermissionRepository.findPermissionCodesByUserId(ADMIN_ID))
                .thenReturn(List.of("item:update", "order:view_all"));

        AdminAccountResponse response = accountService.create(operator,
                new AdminAccountRequest(PHONE, null, RAW_PASSWORD, "审核二号",
                        List.of("item:update", "order:view_all")));

        assertThat(response.id()).isEqualTo(ADMIN_ID);
        assertThat(response.role()).isEqualTo(UserRole.ADMIN);
        assertThat(response.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(response.permissions()).containsExactly("item:update", "order:view_all");

        ArgumentCaptor<SysUser> userCaptor = ArgumentCaptor.forClass(SysUser.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        SysUser saved = userCaptor.getValue();
        assertThat(saved.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.getPassword()).isNotEqualTo(RAW_PASSWORD).startsWith("$2");
        assertThat(passwordEncoder.matches(RAW_PASSWORD, saved.getPassword())).isTrue();

        ArgumentCaptor<SysUserPermission> grantCaptor = ArgumentCaptor.forClass(SysUserPermission.class);
        verify(userPermissionRepository, org.mockito.Mockito.times(2)).save(grantCaptor.capture());
        assertThat(grantCaptor.getAllValues())
                .allSatisfy(grant -> {
                    assertThat(grant.getId().getUserId()).isEqualTo(ADMIN_ID);
                    assertThat(grant.getGrantedBy()).isEqualTo(OPERATOR_ID);
                });
        assertThat(grantCaptor.getAllValues())
                .extracting(grant -> grant.getId().getPermissionId())
                .containsExactly(1L, 2L);
        verify(userPermissionRepository).deleteByIdUserId(ADMIN_ID);
    }

    @Test
    @DisplayName("创建管理员：手机号重复返回 40002")
    void create_shouldRejectDuplicatePhone() {
        when(userRepository.existsByPhone(PHONE)).thenReturn(true);

        BizException ex = catchThrowableOfType(BizException.class,
                () -> accountService.create(operator,
                        new AdminAccountRequest(PHONE, null, RAW_PASSWORD, "审核二号", List.of())));

        assertThat(ex.getCode()).isEqualTo(40002);
        verify(userRepository, never()).saveAndFlush(any(SysUser.class));
    }

    @Test
    @DisplayName("授权：交易类权限不可授予管理员，返回 40005")
    void create_shouldRejectTransactionPermission() {
        BizException ex = catchThrowableOfType(BizException.class,
                () -> accountService.create(operator,
                        new AdminAccountRequest(PHONE, null, RAW_PASSWORD, "审核二号",
                                List.of("order:create"))));

        assertThat(ex.getCode()).isEqualTo(40005);
        assertThat(ex.getMessage()).contains("order:create");
        verify(userRepository, never()).saveAndFlush(any(SysUser.class));
    }

    @Test
    @DisplayName("更新权限：先删后插，立即覆盖旧授权")
    void updatePermissions_shouldReplaceOldGrants() {
        SysUser admin = user(ADMIN_ID, UserRole.ADMIN);
        when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin));
        when(permissionRepository.findByCode("item:create"))
                .thenReturn(Optional.of(permission(3L, "item:create")));
        when(userPermissionRepository.findPermissionCodesByUserId(ADMIN_ID))
                .thenReturn(List.of("item:create"));

        AdminAccountResponse response = accountService.updatePermissions(operator, ADMIN_ID,
                List.of("item:create", "item:create"));

        assertThat(response.permissions()).containsExactly("item:create");
        verify(userPermissionRepository).deleteByIdUserId(ADMIN_ID);

        ArgumentCaptor<SysUserPermission> captor = ArgumentCaptor.forClass(SysUserPermission.class);
        verify(userPermissionRepository).save(captor.capture());
        assertThat(captor.getValue().getId().getPermissionId()).isEqualTo(3L);
        assertThat(captor.getValue().getGrantedBy()).isEqualTo(OPERATOR_ID);
    }

    @Test
    @DisplayName("更新权限：非管理员账号返回 40006")
    void updatePermissions_shouldRejectNonAdmin() {
        SysUser normalUser = user(11L, UserRole.USER);
        when(userRepository.findById(11L)).thenReturn(Optional.of(normalUser));

        BizException ex = catchThrowableOfType(BizException.class,
                () -> accountService.updatePermissions(operator, 11L, List.of("item:update")));

        assertThat(ex.getCode()).isEqualTo(40006);
        verify(userPermissionRepository, never()).deleteByIdUserId(anyLong());
    }

    @Test
    @DisplayName("更新权限：账号不存在返回 40400")
    void updatePermissions_shouldRejectUnknownAccount() {
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        BizException ex = catchThrowableOfType(BizException.class,
                () -> accountService.updatePermissions(operator, 404L, List.of()));

        assertThat(ex.getCode()).isEqualTo(40400);
    }

    @Test
    @DisplayName("账号列表：分页返回管理员及其权限点")
    void list_shouldReturnPageWithPermissions() {
        SysUser admin = user(ADMIN_ID, UserRole.ADMIN);
        PageImpl<SysUser> page = new PageImpl<>(List.of(admin), PageRequest.of(0, 20), 1);
        when(userRepository.searchByRole(eq(UserRole.ADMIN), isNull(), any(Pageable.class)))
                .thenReturn(page);
        when(userPermissionRepository.findPermissionCodesByUserId(ADMIN_ID))
                .thenReturn(List.of("item:update"));

        PageResult<AdminAccountResponse> result = accountService.list(null, 1, 20);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.pageSize()).isEqualTo(20);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().get(0).permissions()).containsExactly("item:update");
    }

    @Test
    @DisplayName("可选权限点：只返回 14 个可授予管理员的权限，并按文档顺序排列")
    void assignablePermissions_shouldFilterAndOrderByCatalog() {
        when(permissionRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                permission(1L, "item:update"),
                permission(2L, "order:create"),
                permission(3L, "staff_application:view"),
                permission(4L, "account:view_all")));

        List<PermissionOptionResponse> options = accountService.assignablePermissions();

        assertThat(options).extracting(PermissionOptionResponse::code)
                .containsExactly("staff_application:view", "item:update");
    }

    private SysUser user(Long id, UserRole role) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setPhone(PHONE);
        user.setPassword(passwordEncoder.encode(RAW_PASSWORD));
        user.setNickname("审核员");
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }

    private SysPermission permission(Long id, String code) {
        SysPermission permission = new SysPermission();
        permission.setId(id);
        permission.setCode(code);
        return permission;
    }
}
