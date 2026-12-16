package com.homeservice;

import com.homeservice.entity.SysPermission;
import com.homeservice.repository.SysPermissionRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端权限点校验测试：管理员需具备对应权限点，超级管理员拥有全部权限点。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminPermissionPointApiTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PermissionMockDataInitializer mockDataInitializer;

    @Autowired
    private SysPermissionRepository permissionRepository;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
        ensurePermission("staff:manage", "staff");
        ensurePermission("evaluation:report_handle", "evaluation");
    }

    /** 超管拥有权限字典中的全部权限；独立测试库需保证本测试用到的权限点存在。 */
    private void ensurePermission(String code, String module) {
        if (permissionRepository.findByCode(code).isEmpty()) {
            SysPermission permission = new SysPermission();
            permission.setCode(code);
            permission.setName(code);
            permission.setModule(module);
            permission.setType("操作");
            permission.setDescription(code);
            permissionRepository.save(permission);
        }
    }

    @Test
    @DisplayName("人员管理：无 staff:manage 权限的管理员 403 + 1003")
    void staffManageRequiresPermission() throws Exception {
        mockMvc.perform(get("/api/v1/admin/staff")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));

        mockMvc.perform(get("/api/v1/admin/staff")
                        .header(AUTH, bearer(data.tokenSuperAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("评价举报处理：无 evaluation:report_handle 权限的管理员 403 + 1003")
    void evaluationReportHandleRequiresPermission() throws Exception {
        mockMvc.perform(get("/api/v1/admin/evaluation-reports")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));

        mockMvc.perform(get("/api/v1/admin/evaluation-reports")
                        .header(AUTH, bearer(data.tokenSuperAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
