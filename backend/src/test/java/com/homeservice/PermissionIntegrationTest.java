package com.homeservice;

import com.homeservice.entity.enums.UserRole;
import com.homeservice.support.PermissionMockDataInitializer;
import com.homeservice.support.PermissionMockDataInitializer.Fixtures;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 权限集成测试：JUnit 5 + SpringBootTest + MockMvc，激活 test Profile 连接 home_service_test。
 *
 * <p>Mock 数据由 {@link PermissionMockDataInitializer} 初始化，配合 {@code @Transactional} 自动回滚。</p>
 *
 * <p>说明：项目实际路由使用 docs/05 的命名，测试中的 7 种越权情形映射到等价接口：</p>
 * <ol>
 *     <li>不登录发布项目 → POST /api/v1/admin/service-items</li>
 *     <li>用户审核入驻申请 → POST /api/v1/admin/staff-applications/{id}/approval</li>
 *     <li>用户 A 改用户 B 的订单 → PATCH /api/v1/orders/{id}/service-time</li>
 *     <li>管理员发布交易（下单） → POST /api/v1/orders（管理员不参与交易）</li>
 *     <li>用户给账号配角色/权限 → PUT /api/v1/admin/accounts/{id}/permissions</li>
 *     <li>伪造 / 过期 Token → GET /api/v1/orders</li>
 *     <li>用户 A 查看用户 B 的订单 → GET /api/v1/orders/{id}</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PermissionIntegrationTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PermissionMockDataInitializer mockDataInitializer;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    @Test
    @DisplayName("1. 不登录发布项目：401 + code 1002")
    void anonymousPublish_shouldReturn401And1002() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("2. 用户审核入驻申请：403 + code 1003")
    void userApproveApplication_shouldReturn403And1003() throws Exception {
        mockMvc.perform(post("/api/v1/admin/staff-applications/1/approval")
                        .header(AUTH, bearer(data.tokenA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("3. 用户 A 修改用户 B 的订单：403 + code 1003")
    void userUpdateOthersOrder_shouldReturn403And1003() throws Exception {
        mockMvc.perform(patch("/api/v1/orders/{id}/service-time", data.orderOfB().getId())
                        .header(AUTH, bearer(data.tokenA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"2099-01-01T10:00:00\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("4. 管理员发布交易（下单）：403 + code 1003")
    void adminCreateTrade_shouldReturn403And1003() throws Exception {
        String body = """
                {
                  "itemId": %d,
                  "quantity": 1,
                  "contactName": "管理员",
                  "contactPhone": "%s",
                  "addressText": "集成测试地址",
                  "serviceStartAt": "2099-01-01T10:00:00"
                }
                """.formatted(data.item().getId(), data.admin().getPhone());
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("5. 用户配置账号角色/权限：403 + code 1003")
    void userGrantRoles_shouldReturn403And1003() throws Exception {
        mockMvc.perform(put("/api/v1/admin/accounts/2/permissions")
                        .header(AUTH, bearer(data.tokenA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionCodes\":[]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("6. 伪造或过期 JWT：401 + code 1002")
    void forgedOrExpiredToken_shouldReturn401And1002() throws Exception {
        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, "Bearer forged.invalid.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));

        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .id("expired-jti")
                .subject(String.valueOf(data.userA().getId()))
                .claim("username", data.userA().getPhone())
                .claim("role", UserRole.USER.name())
                .issuedAt(Date.from(Instant.now().minus(3, ChronoUnit.HOURS)))
                .expiration(Date.from(Instant.now().minus(1, ChronoUnit.HOURS)))
                .signWith(key)
                .compact();
        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("7. 用户 A 查看用户 B 的订单详情：403 + code 80005")
    void userViewOthersOrder_shouldReturn403And80005() throws Exception {
        mockMvc.perform(get("/api/v1/orders/{id}", data.orderOfB().getId())
                        .header(AUTH, bearer(data.tokenA())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(80005));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
