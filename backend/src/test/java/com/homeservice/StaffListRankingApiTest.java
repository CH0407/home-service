package com.homeservice;

import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScoreRepository;
import com.homeservice.support.StaffRankingCheatDataInitializer;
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
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 公开服务人员列表排名展示测试。
 *
 * <p>覆盖：默认 rank 排序、sort=default 回退、非法 sort 参数、冻结人员不展示等级、
 * 响应只返回等级不返回原始分数。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StaffListRankingApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StaffRankingCheatDataInitializer dataInitializer;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private StaffScoreRepository scoreRepository;

    private String keyword;
    private Staff low;
    private Staff high;
    private Staff unranked;

    @BeforeEach
    void setUp() {
        keyword = "RANK" + System.nanoTime();
        low = createStaff("低分人员", 0);
        high = createStaff("高分人员", 1);
        unranked = createStaff("无分人员", 2);
        saveScore(low, "60.00", ScoreLevel.PASS, false);
        saveScore(high, "90.00", ScoreLevel.EXCELLENT, false);
    }

    @Test
    @DisplayName("默认按排名降序：高分在前，无分在后，返回等级且不返回原始分数")
    void defaultSort_shouldOrderByRankAndExposeLevelOnly() throws Exception {
        mockMvc.perform(get("/api/v1/staff").param("keyword", keyword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.records[0].id").value(high.getId()))
                .andExpect(jsonPath("$.data.records[0].level").value("EXCELLENT"))
                .andExpect(jsonPath("$.data.records[0].levelLabel").value("优秀"))
                .andExpect(jsonPath("$.data.records[0].score").doesNotExist())
                .andExpect(jsonPath("$.data.records[1].id").value(low.getId()))
                .andExpect(jsonPath("$.data.records[1].level").value("PASS"))
                .andExpect(jsonPath("$.data.records[2].id").value(unranked.getId()))
                .andExpect(jsonPath("$.data.records[2].level").doesNotExist());
    }

    @Test
    @DisplayName("sort=default：回退为 id 倒序")
    void sortDefault_shouldFallbackToIdDesc() throws Exception {
        mockMvc.perform(get("/api/v1/staff").param("keyword", keyword).param("sort", "default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.records[0].id").value(unranked.getId()))
                .andExpect(jsonPath("$.data.records[1].id").value(high.getId()))
                .andExpect(jsonPath("$.data.records[2].id").value(low.getId()));
    }

    @Test
    @DisplayName("冻结得分不进排名且不返回等级")
    void frozenScore_shouldBeTreatedAsUnranked() throws Exception {
        StaffScore score = scoreRepository.findByUserId(high.getUserId()).orElseThrow();
        score.setFrozen(Boolean.TRUE);
        scoreRepository.save(score);

        mockMvc.perform(get("/api/v1/staff").param("keyword", keyword).param("sort", "rank"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].id").value(low.getId()))
                .andExpect(jsonPath("$.data.records[0].level").value("PASS"))
                .andExpect(jsonPath("$.data.records[1].id").value(unranked.getId()))
                .andExpect(jsonPath("$.data.records[2].id").value(high.getId()))
                .andExpect(jsonPath("$.data.records[2].level").doesNotExist());
    }

    @Test
    @DisplayName("非法 sort 参数：400 + 10001")
    void invalidSort_shouldReturn10001() throws Exception {
        mockMvc.perform(get("/api/v1/staff").param("sort", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("人员详情返回等级且不返回原始分数")
    void detail_shouldReturnLevelOnly() throws Exception {
        mockMvc.perform(get("/api/v1/staff/{id}", high.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level").value("EXCELLENT"))
                .andExpect(jsonPath("$.data.levelLabel").value("优秀"))
                .andExpect(jsonPath("$.data.score").doesNotExist());
    }

    @Test
    @DisplayName("公开列表与详情不返回内部账号 ID userId，手机号脱敏")
    void publicEndpoints_shouldNotExposeUserIdAndMaskPhone() throws Exception {
        mockMvc.perform(get("/api/v1/staff").param("keyword", keyword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].userId").doesNotExist())
                .andExpect(jsonPath("$.data.records[0].phone")
                        .value(org.hamcrest.Matchers.matchesPattern("\\d{3}\\*{4}\\d{4}")));

        mockMvc.perform(get("/api/v1/staff/{id}", high.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").doesNotExist())
                .andExpect(jsonPath("$.data.phone")
                        .value(org.hamcrest.Matchers.matchesPattern("\\d{3}\\*{4}\\d{4}")));
    }

    private Staff createStaff(String title, int index) {
        SysUser user = dataInitializer.createUser(title, UserRole.STAFF, LocalDateTime.now().minusDays(30));
        Staff staff = new Staff();
        staff.setUserId(user.getId());
        staff.setName(title + "-" + keyword + "-" + index);
        staff.setPhone(user.getPhone());
        staff.setServiceType("排名测试");
        staff.setServedCount(0);
        staff.setStatus(StaffStatus.IDLE);
        staff.setBlockedFlag(Boolean.FALSE);
        return staffRepository.save(staff);
    }

    private void saveScore(Staff staff, String value, ScoreLevel level, boolean frozen) {
        StaffScore score = new StaffScore();
        score.setUserId(staff.getUserId());
        score.setScore(new BigDecimal(value));
        score.setLevel(level);
        score.setFrozen(frozen);
        scoreRepository.save(score);
    }
}
