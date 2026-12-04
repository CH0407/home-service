package com.homeservice.service;

import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.service.StaffScoreCalculator.RankingConfig;
import com.homeservice.service.StaffScoreCalculator.ScoreResult;
import com.homeservice.service.StaffScoreCalculator.StaffStats;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaffScoreCalculatorTest {

    /** 测试参数：五维度权重 40/25/10/15/10，举报每次扣 5，等级阈值 85/70/60。 */
    private RankingConfig config() {
        return new RankingConfig(0.40, 0.25, 0.10, 0.15, 0.10, 3.5, 5, 30, 5, 85, 70, 60);
    }

    @Test
    @DisplayName("新服务人员：无成交、无评价时按先验 3.5 计算，得分 53.0，等级新手")
    void newStaffShouldUsePriorRating() {
        ScoreResult result = StaffScoreCalculator.calcScore(StaffStats.empty(), config());

        assertEquals(new BigDecimal("53.0"), result.score());
        assertEquals(ScoreLevel.IMPROVING, result.level());
        assertEquals("新手", result.level().label());
        assertEquals(new BigDecimal("0.0"), result.penalty());
        assertNotNull(result.detail());
    }

    @Test
    @DisplayName("活跃服务人员：评分 4.8、成交 20 单、资质 50 分时得分 85.1，等级优秀")
    void activeStaffShouldBeExcellent() {
        // 先验 5 × 3.5 + 实际评分 198.5，评价 40 条 => 贝叶斯评分 4.8
        StaffStats stats = new StaffStats(20, 0, 40, 198.5, 50, 0);

        ScoreResult result = StaffScoreCalculator.calcScore(stats, config());

        assertEquals(new BigDecimal("85.1"), result.score());
        assertEquals(ScoreLevel.EXCELLENT, result.level());
        assertEquals("优秀", result.level().label());
        assertEquals(new BigDecimal("0.0"), result.penalty());
    }

    @Test
    @DisplayName("取消率过高：取消控制维度下降，分数被扣减且不会为负")
    void highCancellationRateShouldReduceScoreSafely() {
        StaffStats normal = new StaffStats(20, 0, 40, 198.5, 50, 0);
        StaffStats highCancel = new StaffStats(5, 15, 20, 100, 50, 0);

        ScoreResult normalResult = StaffScoreCalculator.calcScore(normal, config());
        ScoreResult highCancelResult = StaffScoreCalculator.calcScore(highCancel, config());

        assertEquals(new BigDecimal("60.5"), highCancelResult.score());
        assertTrue(highCancelResult.score().compareTo(normalResult.score()) < 0);
        assertTrue(highCancelResult.score().compareTo(BigDecimal.ZERO) >= 0);
        assertTrue(highCancelResult.penalty().compareTo(BigDecimal.ZERO) > 0);

        BigDecimal cancellationRate = (BigDecimal) highCancelResult.detail().get("cancellationRate");
        assertEquals(new BigDecimal("0.75"), cancellationRate);
    }

    @Test
    @DisplayName("举报成立 3 次：举报控制维度下降，penalty 为 15，得分 83.6")
    void threeVerifiedReportsShouldReduceReportControl() {
        StaffStats stats = new StaffStats(20, 0, 40, 198.5, 50, 3);

        ScoreResult result = StaffScoreCalculator.calcScore(stats, config());

        assertEquals(new BigDecimal("15.0"), result.penalty());
        assertEquals(new BigDecimal("83.6"), result.score());
        assertEquals("良好", result.level().label());
    }
}
