package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.dto.LoginRequest;
import com.jiazheng.homeservice.dto.LoginResponse;
import com.jiazheng.homeservice.dto.RegisterRequest;
import com.jiazheng.homeservice.dto.RegisterResponse;
import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.exception.ApiException;
import com.jiazheng.homeservice.exception.ErrorCode;
import com.jiazheng.homeservice.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * API 注册 / 登录实现。
 *
 * <p>注册只创建 USER 角色，不接受外部传入角色；登录失败统一返回同一错误，
 * 并在用户不存在时执行一次 dummy BCrypt 校验，降低响应时间差。</p>
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final String ROLE_USER = "USER";
    private static final String STATUS_NORMAL = "正常";
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenService authTokenService;
    private final String dummyPasswordHash;

    public AuthServiceImpl(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           AuthTokenService authTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authTokenService = authTokenService;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing-only");
    }

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String phone = request.phone().trim();
        String nickname = StringUtils.hasText(request.nickname())
                ? request.nickname().trim()
                : username;

        if (userRepository.existsByUsername(username)) {
            throw new ApiException(ErrorCode.USERNAME_EXISTS);
        }
        if (userRepository.existsByPhone(phone)) {
            throw new ApiException(ErrorCode.PHONE_EXISTS);
        }

        User user = new User();
        user.setUsername(username);
        user.setPhone(phone);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickname(nickname);
        user.setRole(ROLE_USER);
        user.setStatus(STATUS_NORMAL);
        user.setSessionVersion(0L);
        user.setCreatedAt(LocalDateTime.now());

        try {
            User saved = userRepository.save(user);
            return new RegisterResponse(saved.getId(), saved.getUsername(), saved.getNickname(), saved.getRole());
        } catch (DataIntegrityViolationException e) {
            // 并发注册时唯一索引兜底；不回显数据库异常内容
            throw new ApiException(ErrorCode.DUPLICATE_ACCOUNT);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String account = request.account().trim();
        Optional<User> found = PHONE_PATTERN.matcher(account).matches()
                ? userRepository.findByPhone(account)
                : userRepository.findByUsername(account);

        User user = found.orElse(null);
        String storedHash = user != null && user.getPassword() != null
                ? user.getPassword()
                : dummyPasswordHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), storedHash);

        // 用户不存在、密码错误、账号不可用统一返回同一错误，避免账号枚举
        if (user == null || !passwordMatches
                || (user.getStatus() != null && !STATUS_NORMAL.equals(user.getStatus()))) {
            throw new ApiException(ErrorCode.LOGIN_FAILED);
        }

        AuthTokenService.IssuedToken issuedToken = authTokenService.issue(user.getId(), user.getRole());
        return new LoginResponse(
                issuedToken.token(),
                "Bearer",
                issuedToken.expiresIn(),
                issuedToken.expiresAt(),
                user.getId(),
                user.getUsername(),
                user.getRole()
        );
    }
}
