package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.LoginRequest;
import com.homeservice.dto.request.RegisterRequest;
import com.homeservice.dto.response.LoginResponse;
import com.homeservice.dto.response.RegisterResponse;
import com.homeservice.dto.response.UserMeResponse;
import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.JwtService;
import com.homeservice.security.TokenBlacklist;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 认证服务单元测试：验证注册校验、BCrypt、统一失败提示与权限点解析，不启动 Spring 容器。 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String PHONE = "13800001234";
    private static final String RAW_PASSWORD = "abc12345";
    private static final String NICKNAME = "测试用户";

    private static Validator validator;

    @Mock
    private SysUserRepository userRepository;

    @Mock
    private SysPermissionRepository permissionRepository;

    @Mock
    private SysUserPermissionRepository userPermissionRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private TokenBlacklist tokenBlacklist;
    @Mock
    private PhoneVerificationService phoneVerificationService;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @InjectMocks
    private AuthService authService;

    @BeforeAll
    static void initValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("注册：默认 USER、ACTIVE，密码以 BCrypt 哈希保存")
    void register_shouldCreateActiveUserWithHashedPassword() {
        when(userRepository.existsByPhone(PHONE)).thenReturn(false);
        when(userRepository.saveAndFlush(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(1L);
            return user;
        });

        RegisterResponse response = authService.register(
                new RegisterRequest(PHONE, null, RAW_PASSWORD, NICKNAME, "123456"));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.phone()).isEqualTo(PHONE);
        assertThat(response.role()).isEqualTo(UserRole.USER);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userRepository).saveAndFlush(captor.capture());
        SysUser saved = captor.getValue();
        assertThat(saved.getRole()).isEqualTo(UserRole.USER);
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.getPassword()).isNotEqualTo(RAW_PASSWORD).startsWith("$2");
        assertThat(passwordEncoder.matches(RAW_PASSWORD, saved.getPassword())).isTrue();
    }

    @Test
    @DisplayName("注册：手机号重复返回 40002")
    void register_shouldRejectDuplicatePhone() {
        when(userRepository.existsByPhone(PHONE)).thenReturn(true);

        BizException ex = catchThrowableOfType(BizException.class,
                () -> authService.register(new RegisterRequest(PHONE, null, RAW_PASSWORD, NICKNAME, "123456")));

        assertThat(ex.getCode()).isEqualTo(40002);
    }

    @Test
    @DisplayName("注册参数：手机号 11 位、昵称 2-20、密码 8 位且含字母数字")
    void registerRequest_shouldEnforceValidationRules() {
        assertThat(violations(new RegisterRequest("1380000123", null, RAW_PASSWORD, NICKNAME, "123456")))
                .anyMatch(message -> message.contains("手机号格式"));
        assertThat(violations(new RegisterRequest(PHONE, null, RAW_PASSWORD, "小", "123456")))
                .anyMatch(message -> message.contains("昵称长度"));
        assertThat(violations(new RegisterRequest(PHONE, null, "abcdefgh", NICKNAME, "123456")))
                .anyMatch(message -> message.contains("字母和数字"));
        assertThat(violations(new RegisterRequest(PHONE, null, "12345678", NICKNAME, "123456")))
                .anyMatch(message -> message.contains("字母和数字"));
        assertThat(violations(new RegisterRequest(PHONE, null, "abc1234", NICKNAME, "123456")))
                .anyMatch(message -> message.contains("8-64"));
        assertThat(violations(new RegisterRequest(PHONE, null, RAW_PASSWORD, NICKNAME, "123456"))).isEmpty();
    }

    @Test
    @DisplayName("登录：返回 Token 与用户信息，普通用户权限点为空")
    void login_shouldReturnTokenAndEmptyPermissionsForUser() {
        SysUser user = user(2L, UserRole.USER, UserStatus.ACTIVE, RAW_PASSWORD);
        when(userRepository.findByUsernameOrPhone(PHONE, PHONE)).thenReturn(Optional.of(user));
        when(userRepository.save(any(SysUser.class))).thenReturn(user);
        when(jwtService.issue(user.getId(), PHONE, UserRole.USER))
                .thenReturn(new JwtService.IssuedToken("jwt-token", "jti-1",
                        Instant.parse("2026-12-03T10:00:00Z")));
        when(jwtService.expirationSeconds()).thenReturn(7200L);

        LoginResponse response = authService.login(new LoginRequest(PHONE, RAW_PASSWORD));

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(7200L);
        assertThat(response.userId()).isEqualTo(2L);
        assertThat(response.role()).isEqualTo(UserRole.USER);
        assertThat(response.permissions()).isEmpty();
    }

    @Test
    @DisplayName("登录：账号不存在、密码错误、被禁用统一提示「手机号或密码错误」")
    void login_shouldUseUnifiedFailureMessage() {
        when(userRepository.findByUsernameOrPhone(PHONE, PHONE)).thenReturn(Optional.empty());
        BizException notFound = catchThrowableOfType(BizException.class,
                () -> authService.login(new LoginRequest(PHONE, RAW_PASSWORD)));
        assertThat(notFound.getCode()).isEqualTo(20001);
        assertThat(notFound.getMessage()).isEqualTo("手机号或密码错误");

        SysUser blocked = user(3L, UserRole.USER, UserStatus.BLOCKED, RAW_PASSWORD);
        when(userRepository.findByUsernameOrPhone(PHONE, PHONE)).thenReturn(Optional.of(blocked));
        BizException banned = catchThrowableOfType(BizException.class,
                () -> authService.login(new LoginRequest(PHONE, RAW_PASSWORD)));
        assertThat(banned.getCode()).isEqualTo(20001);
        assertThat(banned.getMessage()).isEqualTo("手机号或密码错误");
    }

    @Test
    @DisplayName("当前用户：管理员返回授权表中的权限点")
    void me_shouldReturnGrantedPermissionsForAdmin() {
        SysUser admin = user(9L, UserRole.ADMIN, UserStatus.ACTIVE, RAW_PASSWORD);
        when(userRepository.findById(9L)).thenReturn(Optional.of(admin));
        when(userPermissionRepository.findPermissionCodesByUserId(9L))
                .thenReturn(List.of("item:update", "order:view_all", "refund:create"));

        UserMeResponse response = authService.me(9L);

        assertThat(response.role()).isEqualTo(UserRole.ADMIN);
        assertThat(response.permissions())
                .containsExactly("item:update", "order:view_all", "refund:create");
    }

    @Test
    @DisplayName("当前用户：超级管理员拥有除交易类外的全部权限点")
    void me_shouldExcludeTransactionPermissionsForSuperAdmin() {
        SysUser root = user(10L, UserRole.SUPER_ADMIN, UserStatus.ACTIVE, RAW_PASSWORD);
        when(userRepository.findById(10L)).thenReturn(Optional.of(root));
        when(permissionRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                permission(1L, "order:create"),
                permission(2L, "payment:create"),
                permission(3L, "item:update"),
                permission(4L, "audit:view")));

        UserMeResponse response = authService.me(10L);

        assertThat(response.permissions()).containsExactly("item:update", "audit:view");
        assertThat(response.permissions()).doesNotContain("order:create", "payment:create");
    }

    private SysUser user(Long id, UserRole role, UserStatus status, String rawPassword) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setPhone(PHONE);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setNickname(NICKNAME);
        user.setRole(role);
        user.setStatus(status);
        return user;
    }

    private SysPermission permission(Long id, String code) {
        SysPermission permission = new SysPermission();
        permission.setId(id);
        permission.setCode(code);
        return permission;
    }

    private Set<String> violations(RegisterRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getMessage)
                .collect(java.util.stream.Collectors.toSet());
    }
}
