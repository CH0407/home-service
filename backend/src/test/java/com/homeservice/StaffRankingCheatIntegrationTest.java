package com.homeservice;

import com.homeservice.entity.RankingConfig;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.RankingConfigRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffScoreRepository;
import com.homeservice.security.JwtService;
import com.homeservice.service.StaffScoreCalculator.StaffStats;
import com.homeservice.service.StaffScoreService;
import com.homeservice.service.StaffStatsService;
import com.homeservice.support.StaffRankingCheatDataInitializer;
import com.homeservice.support.StaffRankingCheatDataInitializer.MutualOrderFixture;
import com.homeservice.support.StaffRankingCheatDataInitializer.NewCustomerReviewFixture;
import com.homeservice.support.StaffRankingCheatDataInitializer.ReportFixture;
import com.homeservice.support.StaffRankingCheatDataInitializer.SelfOrderFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 服务人员排名防刷集成测试。
 *
 * <p>覆盖四类作弊/异常场景：互相下单刷成交、自买自接、新注册客户批量好评、举报成立扣分。
 * 数据由 {@link StaffRankingCheatDataInitializer} 的场景构造方法准备，测试类事务结束后自动回滚。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StaffRankingCheatIntegrationTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StaffRankingCheatDataInitializer data;

    @Autowired
    private StaffStatsService statsService;

    @Autowired
    private StaffScoreService scoreService;

    @Autowired
    private StaffScoreRepository scoreRepository;

    @Autowired
    private ServiceOrderRepository orderRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RankingConfigRepository rankingConfigRepository;

    @Test
    @DisplayName("1. 互相下单 10 单并互评：A 的成交只按最早 3 单计算")
    void mutualOrders_onlyEarliestThreeOrdersCounted() {
        MutualOrderFixture fixture = data.buildMutualOrderScenario(10);

        StaffStats stats = statsService.collect(fixture.staffUserA().getId());
        assertEquals(3, stats.completedOrders(), "同一客户只应计入最早 3 单");
        assertEquals(3.0, stats.reviewCount(), 1e-6, "只应计入 3 条评价");
        assertEquals(15.0, stats.ratingSum(), 1e-6, "3 条五星评价合计 15 分");

        scoreService.recalculate(fixture.staffUserA().getId(), "防刷测试");
        Map<String, Object> detail = detailOf(fixture.staffUserA().getId());
        assertEquals(2.5, number(detail, "volumeScore"), 1e-6, "成交得分按 3/30 计算为 2.5");
        StaffScore score = scoreRepository.findByUserId(fixture.staffUserA().getId()).orElseThrow();
        assertEquals(0, score.getScore().compareTo(new BigDecimal("70.0")));
    }

    @Test
    @DisplayName("2. 服务人员对自己发布的项目下单：403 + 1003，订单不落库")
    void selfOrder_rejectedWith1003() throws Exception {
        SelfOrderFixture fixture = data.buildSelfOrderScenario();
        String token = jwtService.issue(fixture.staffUser().getId(), fixture.staffUser().getPhone(),
                UserRole.STAFF).token();

        String body = """
                {
                  "itemId": %d,
                  "quantity": 1,
                  "staffId": %d,
                  "contactName": "自买自接",
                  "contactPhone": "%s",
                  "addressText": "防刷测试地址",
                  "serviceStartAt": "%s"
                }
                """.formatted(fixture.item().getId(), fixture.staff().getId(),
                fixture.staffUser().getPhone(), LocalDateTime.now().plusDays(1).withNano(0));

        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));

        assertTrue(orderRepository.findByUserIdAndStatusIn(fixture.staffUser().getId(),
                        List.of(OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED)).isEmpty(),
                "自买自接被拒绝后不应产生订单");
    }

    @Test
    @DisplayName("3. 注册 1 天的客户提交 20 条好评：reviewSum 与 reviewCount 各乘 0.5")
    void newCustomerReviews_countedAtHalfWeight() {
        NewCustomerReviewFixture fixture = data.buildNewCustomerReviewScenario(20);

        StaffStats stats = statsService.collect(fixture.staffUser().getId());
        assertEquals(20, stats.completedOrders());
        assertEquals(10.0, stats.reviewCount(), 1e-6, "20 条评价各按 0.5 权重，合计 10");
        assertEquals(50.0, stats.ratingSum(), 1e-6, "20 条五星评价按半权合计 50");

        scoreService.recalculate(fixture.staffUser().getId(), "防刷测试");
        Map<String, Object> detail = detailOf(fixture.staffUser().getId());
        assertEquals(4.5, number(detail, "bayesRating"), 1e-6);
        assertEquals(36.0, number(detail, "ratingScore"), 1e-6);
    }

    @Test
    @DisplayName("4. 服务人员被 3 次举报且均成立：处罚分 15，举报控制降至 85")
    void threeValidReports_penaltyFifteen() {
        ReportFixture fixture = data.buildValidReportScenario(3);

        StaffStats stats = statsService.collect(fixture.staffUser().getId());
        assertEquals(3, stats.reportCount(), "应统计到 3 次举报成立");
        assertEquals(0.0, stats.reviewCount(), 1e-6, "举报成立的评价不计入评分");

        scoreService.recalculate(fixture.staffUser().getId(), "防刷测试");
        Map<String, Object> detail = detailOf(fixture.staffUser().getId());
        assertEquals(15.0, number(detail, "reportPenalty"), 1e-6, "3 次举报 × 每次 5 分 = 15");
        assertEquals(85.0, number(detail, "reportScore") / 0.10, 1e-6, "举报控制维度应为 85");
        StaffScore score = scoreRepository.findByUserId(fixture.staffUser().getId()).orElseThrow();
        assertEquals(0, score.getScore().compareTo(new BigDecimal("54.0")));
    }

    @Test
    @DisplayName("5. 防刷参数可配置：max_orders_per_customer=1 时互刷只计 1 单")
    void antiCheatConfig_maxOrdersPerCustomerIsConfigurable() {
        updateConfig("max_orders_per_customer", "1");
        MutualOrderFixture fixture = data.buildMutualOrderScenario(10);

        StaffStats stats = statsService.collect(fixture.staffUserA().getId());
        assertEquals(1, stats.completedOrders(), "配置为 1 后同一客户只应计入 1 单");
        assertEquals(1.0, stats.reviewCount(), 1e-6);
    }

    @Test
    @DisplayName("6. 防刷参数可配置：new_customer_weight=1 时新客评价按全权计入")
    void antiCheatConfig_newCustomerWeightIsConfigurable() {
        updateConfig("new_customer_weight", "1");
        NewCustomerReviewFixture fixture = data.buildNewCustomerReviewScenario(20);

        StaffStats stats = statsService.collect(fixture.staffUser().getId());
        assertEquals(20.0, stats.reviewCount(), 1e-6, "配置为 1 后新客评价按全权计入");
        assertEquals(100.0, stats.ratingSum(), 1e-6);
    }

    private void updateConfig(String key, String value) {
        RankingConfig config = rankingConfigRepository.findById(key).orElseThrow();
        config.setConfigValue(value);
        rankingConfigRepository.save(config);
    }

    private Map<String, Object> detailOf(Long userId) {
        StaffScore score = scoreRepository.findByUserId(userId).orElseThrow();
        return jsonMapper.readValue(score.getDetailJson(), new TypeReference<Map<String, Object>>() {
        });
    }

    private double number(Map<String, Object> detail, String key) {
        Object value = detail.get(key);
        assertTrue(value instanceof Number, "detail_json 缺少数值字段：" + key);
        return ((Number) value).doubleValue();
    }
}
