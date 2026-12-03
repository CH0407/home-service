package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.LoginRequest;
import com.homeservice.dto.request.RegisterRequest;
import com.homeservice.dto.response.LoginResponse;
import com.homeservice.dto.response.RegisterResponse;
import com.homeservice.dto.response.UserMeResponse;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.security.JwtService;
import com.homeservice.security.TokenBlacklist;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 注册、登录、当前用户与登出。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
public class AuthService {

    private final SysUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenBlacklist tokenBlacklist;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String phone = request.phone().trim();
        String username = blankToNull(request.username());
        if (userRepository.existsByPhone(phone)) {
            throw new BizException(40002, "手机号已被注册", HttpStatus.CONFLICT);
        }
        if (username != null && userRepository.existsByUsername(username)) {
            throw new BizException(40001, "用户名已被注册", HttpStatus.CONFLICT);
        }

        SysUser user = new SysUser();
        user.setPhone(phone);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickname(blankToNull(request.nickname()) == null
                ? "用户" + phone.substring(phone.length() - 4)
                : request.nickname().trim());
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setSessionVersion(0L);
        try {
            return RegisterResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(40003, "用户名或手机号已被注册", HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String account = request.account().trim();
        SysUser user = userRepository.findByUsernameOrPhone(account, account).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())
                || user.getStatus() != UserStatus.ACTIVE) {
            // 不区分账号不存在与密码错误，避免账号枚举
            throw new BizException(20001, "用户名或密码错误", HttpStatus.UNAUTHORIZED);
        }

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        String loginName = user.getUsername() != null ? user.getUsername() : user.getPhone();
        JwtService.IssuedToken issued = jwtService.issue(user.getId(), loginName, user.getRole());
        return new LoginResponse(issued.token(), "Bearer", jwtService.expirationSeconds(),
                issued.expiresAt().toString(), user.getId(), user.getUsername(), user.getNickname(), user.getRole());
    }

    @Transactional(readOnly = true)
    public UserMeResponse me(Long userId) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(40100, "未登录或登录已失效", HttpStatus.UNAUTHORIZED));
        return UserMeResponse.from(user);
    }

    public void logout(AuthUser user) {
        if (user != null) {
            tokenBlacklist.revoke(user.jti(), user.expiresAt());
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
