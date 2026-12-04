package com.homeservice;

import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScoreRepository;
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

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 我的信用分接口 {@code GET /api/v1/me/score} 的集成测试。
 *
 * <ul>
 *   <li>STAFF 访问：200，返回总分、等级与五个维度；</li>
 *   <li>USER 访问：403 + 1003，越权拦截。</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MeScoreApiTest {

    private static final String AUTH = "Authorization";
    private static final String DETAIL_JSON = """
            {"ratingScore":40.00,"volumeScore":25.00,"qualificationScore":10.00,
             "cancellationScore":15.00,"reportScore":10.00}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PermissionMockDataInitializer mockDataInitializer;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private StaffScoreRepository scoreRepository;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
        createStaffProfile(data.staff().getId(), data.staff().getPhone());
        createScore(data.staff().getId());
    }

    @Test
    @DisplayName("服务人员查询我的信用分：200，返回总分、等级与五个维度")
    void staffCanViewOwnScore() throws Exception {
        mockMvc.perform(get("/api/v1/me/score")
                        .header(AUTH, bearer(data.tokenStaff())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.score").value(86.5))
                .andExpect(jsonPath("$.data.level").value("EXCELLENT"))
                .andExpect(jsonPath("$.data.levelLabel").value("优秀"))
                .andExpect(jsonPath("$.data.dimensions.length()").value(5))
                .andExpect(jsonPath("$.data.dimensions[0].key").value("rating"))
                .andExpect(jsonPath("$.data.dimensions[4].key").value("report"))
                .andExpect(jsonPath("$.data.suggestion").isNotEmpty());
    }

    @Test
    @DisplayName("普通用户查询我的信用分：403 + 1003")
    void userCannotViewScore() throws Exception {
        mockMvc.perform(get("/api/v1/me/score")
                        .header(AUTH, bearer(data.tokenA())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    private void createStaffProfile(Long userId, String phone) {
        Staff staff = new Staff();
        staff.setUserId(userId);
        staff.setName("信用测试人员");
        staff.setPhone(phone);
        staff.setServiceType("保洁");
        staff.setServedCount(0);
        staff.setStatus(StaffStatus.IDLE);
        staffRepository.save(staff);
    }

    private void createScore(Long userId) {
        StaffScore score = new StaffScore();
        score.setUserId(userId);
        score.setScore(new BigDecimal("86.50"));
        score.setLevel(ScoreLevel.EXCELLENT);
        score.setDetailJson(DETAIL_JSON);
        score.setFrozen(Boolean.FALSE);
        scoreRepository.save(score);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
