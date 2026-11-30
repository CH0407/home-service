package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.User;
import com.jiazheng.homeservice.repository.UserRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 用户业务层：注册与登录校验
 */
@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** 用户名是否已被注册 */
    public boolean usernameExists(String username) {
        return StringUtils.hasText(username) && userRepository.existsByUsername(username.trim());
    }

    /** 注册：密码加密存储，昵称缺省时使用用户名 */
    public User register(User user) {
        user.setUsername(user.getUsername().trim());
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        if (!StringUtils.hasText(user.getNickname())) {
            user.setNickname(user.getUsername());
        }
        user.setCreatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    /** 登录校验：用户名存在且密码匹配时返回用户 */
    public Optional<User> login(String username, String rawPassword) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(rawPassword)) {
            return Optional.empty();
        }
        return userRepository.findByUsername(username.trim())
                .filter(user -> passwordEncoder.matches(rawPassword, user.getPassword()));
    }
}
