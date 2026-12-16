package com.homeservice;

import com.homeservice.support.PermissionMockDataInitializer;
import com.homeservice.support.PermissionMockDataInitializer.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 平台参数中心接口。
 *
 * <ul>
 *   <li>查看：ADMIN / SUPER_ADMIN 允许；</li>
 *   <li>修改：需 platform:config，未授权管理员返回 403；</li>
 *   <li>类型校验：抽成比例超出 0–1 返回 400 + 10001。</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PlatformConfigApiTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PermissionMockDataInitializer mockDataInitializer;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    @Test
    @DisplayName("管理员查看平台参数：允许")
    void adminCanList() throws Exception {
        mockMvc.perform(get("/api/v1/admin/platform-configs")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("普通用户查看平台参数：403")
    void userCannotList() throws Exception {
        mockMvc.perform(get("/api/v1/admin/platform-configs")
                        .header(AUTH, bearer(data.tokenA())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("未授权管理员修改参数：403 + 1003")
    void adminWithoutPermissionCannotUpdate() throws Exception {
        mockMvc.perform(put("/api/v1/admin/platform-configs/settlement.commission_rate")
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"configValue\":\"0.08\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("超级管理员修改抽成比例：成功并回显新值")
    void superAdminCanUpdateRate() throws Exception {
        mockMvc.perform(put("/api/v1/admin/platform-configs/settlement.commission_rate")
                        .header(AUTH, bearer(data.tokenSuperAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"configValue\":\"0.08\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configKey").value("settlement.commission_rate"))
                .andExpect(jsonPath("$.data.configValue").value("0.08"));
    }

    @Test
    @DisplayName("抽成比例超出 0–1：400 + 10001")
    void invalidRateRejected() throws Exception {
        mockMvc.perform(put("/api/v1/admin/platform-configs/settlement.commission_rate")
                        .header(AUTH, bearer(data.tokenSuperAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"configValue\":\"1.5\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("整数参数填写非数字：400 + 10001")
    void invalidIntRejected() throws Exception {
        mockMvc.perform(put("/api/v1/admin/platform-configs/booking.slot_minutes")
                        .header(AUTH, bearer(data.tokenSuperAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"configValue\":\"thirty\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("不存在的配置键：404 + 40400")
    void unknownKeyReturns404() throws Exception {
        mockMvc.perform(put("/api/v1/admin/platform-configs/not.exists")
                        .header(AUTH, bearer(data.tokenSuperAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"configValue\":\"x\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
