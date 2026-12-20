package com.homeservice;

import com.homeservice.entity.AuditLog;
import com.homeservice.repository.AuditLogRepository;
import com.homeservice.support.PermissionMockDataInitializer;
import com.homeservice.support.PermissionMockDataInitializer.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 导出数量上限校验：通过测试配置把单次上限调成 1 条，验证超限拦截与失败审计。
 */
@SpringBootTest(properties = "app.data.export-max-rows=1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminDataExportLimitApiTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PermissionMockDataInitializer mockDataInitializer;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    @Test
    @DisplayName("超过导出上限：返回 400 + 180001，提示缩小筛选范围并记录失败审计")
    void exportOverLimitRejectedAndAudited() throws Exception {
        mockMvc.perform(get("/api/v1/admin/data/USERS/export")
                        .param("format", "csv")
                        .header(AUTH, bearer(data.tokenSuperAdmin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(180001))
                .andExpect(jsonPath("$.message", containsString("超过单次导出上限 1 条")))
                .andExpect(jsonPath("$.message", containsString("缩小筛选范围")));

        AuditLog log = latestExportLog();
        assertNotNull(log);
        assertEquals("FAILURE", log.getResult().name());
        assertTrue(log.getNote().contains("数据类型=用户数据(USERS)"));
        assertTrue(log.getNote().contains("导出数据量=0"));
        assertTrue(log.getNote().contains("超过单次导出上限"));
    }

    @Test
    @DisplayName("等于上限：唯一条件筛选 1 条时正常导出")
    void exportAtLimitSucceeds() throws Exception {
        String phone = data.userA().getPhone();
        mockMvc.perform(get("/api/v1/admin/data/USERS/export")
                        .param("format", "csv")
                        .param("keyword", phone)
                        .header(AUTH, bearer(data.tokenSuperAdmin())))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Export-Count", "1"));

        AuditLog log = latestExportLog();
        assertNotNull(log);
        assertEquals("SUCCESS", log.getResult().name());
        assertTrue(log.getNote().contains("导出数据量=1"));
    }

    private AuditLog latestExportLog() {
        return auditLogRepository.findAll().stream()
                .filter(log -> "DATA".equals(log.getModule()) && "EXPORT".equals(log.getAction()))
                .reduce((first, second) -> second)
                .orElse(null);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
