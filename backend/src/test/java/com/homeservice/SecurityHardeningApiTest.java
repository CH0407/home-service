package com.homeservice;

import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.support.PermissionMockDataInitializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 第 8 课安全加固接口测试：安全响应头、requestId、请求体大小限制、登录失败锁定。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityHardeningApiTest {

    private static final String RAW_PASSWORD = "Test@1234";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SysUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PermissionMockDataInitializer permissionMockDataInitializer;

    @Test
    @DisplayName("安全响应头与 X-Request-Id 均存在")
    void securityHeadersAndRequestIdShouldBePresent() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("default-src 'self'")))
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    @DisplayName("普通请求体超过 100KB：413 + 10001")
    void oversizedJsonBodyShouldBeRejected() throws Exception {
        String huge = "{\"account\":\"" + "a".repeat(110 * 1024) + "\",\"password\":\"abc12345\"}";
        mockMvc.perform(post("/api/v1/auth/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(huge))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("连续 5 次密码错误锁定 10 分钟：正确密码也被拒绝，解锁后可登录")
    void loginShouldLockAfterFiveFailures() throws Exception {
        String phone = "139" + String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));
        SysUser user = new SysUser();
        user.setPhone(phone);
        user.setNickname("锁定测试");
        user.setPassword(passwordEncoder.encode(RAW_PASSWORD));
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setSessionVersion(0L);
        user = userRepository.save(user);

        String wrongBody = """
                {"account":"%s","password":"Wrong@1234"}
                """.formatted(phone);
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/tokens")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(wrongBody))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(20001));
        }

        SysUser locked = userRepository.findById(user.getId()).orElseThrow();
        assertThat(locked.getLockedUntil()).isAfter(LocalDateTime.now());

        String rightBody = """
                {"account":"%s","password":"%s"}
                """.formatted(phone, RAW_PASSWORD);
        mockMvc.perform(post("/api/v1/auth/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rightBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(20001))
                .andExpect(jsonPath("$.message").value("手机号或密码错误"));

        locked.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        userRepository.save(locked);

        mockMvc.perform(post("/api/v1/auth/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rightBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty());

        SysUser afterLogin = userRepository.findById(user.getId()).orElseThrow();
        assertThat(afterLogin.getLoginFailCount()).isZero();
        assertThat(afterLogin.getLockedUntil()).isNull();
    }

    @Test
    @DisplayName("工作台：普通用户只返回自己的订单，不泄露他人订单与全局统计")
    void dashboardShouldScopeOrdersToCurrentUser() throws Exception {
        var data = permissionMockDataInitializer.initialize();

        mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + data.tokenA()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCount").value(0))
                .andExpect(jsonPath("$.data.revenueFen").value(0))
                .andExpect(jsonPath("$.data.recentOrders").isEmpty());
    }
}
