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
 * 排名权重配置接口的越权测试。
 *
 * <ul>
 *   <li>查看：ADMIN / SUPER_ADMIN 允许；</li>
 *   <li>修改：仅持有 ranking:config 的 SUPER_ADMIN 允许；</li>
 *   <li>USER / STAFF / ADMIN 修改均返回 403 + 1003；</li>
 *   <li>权重合计不等于 1 时返回 400 + 10001。</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RankingConfigPermissionTest {

    private static final String AUTH = "Authorization";
    private static final String VALID_BODY = """
            {
              "weightRating": 0.40,
              "weightVolume": 0.25,
              "weightQualification": 0.10,
              "weightCancellation": 0.15,
              "weightReport": 0.10
            }
            """;
    private static final String INVALID_SUM_BODY = """
            {
              "weightRating": 0.50,
              "weightVolume": 0.50,
              "weightQualification": 0.50,
              "weightCancellation": 0.50,
              "weightReport": 0.50
            }
            """;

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
    @DisplayName("普通用户修改权重：403 + 1003")
    void userCannotUpdateWeights() throws Exception {
        mockMvc.perform(put("/api/v1/admin/ranking-config")
                        .header(AUTH, bearer(data.tokenA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("服务人员修改权重：403 + 1003")
    void staffCannotUpdateWeights() throws Exception {
        mockMvc.perform(put("/api/v1/admin/ranking-config")
                        .header(AUTH, bearer(data.tokenStaff()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("管理员修改权重：无 ranking:config 权限，403 + 1003")
    void adminCannotUpdateWeights() throws Exception {
        mockMvc.perform(put("/api/v1/admin/ranking-config")
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("超级管理员修改权重：合计为 1 时成功")
    void superAdminCanUpdateWeights() throws Exception {
        mockMvc.perform(put("/api/v1/admin/ranking-config")
                        .header(AUTH, bearer(data.tokenSuperAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("超级管理员修改权重：合计不为 1 时 400 + 10001")
    void superAdminInvalidSumRejected() throws Exception {
        mockMvc.perform(put("/api/v1/admin/ranking-config")
                        .header(AUTH, bearer(data.tokenSuperAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_SUM_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("管理员查看排名配置：允许")
    void adminCanViewWeights() throws Exception {
        mockMvc.perform(get("/api/v1/admin/ranking-config")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
