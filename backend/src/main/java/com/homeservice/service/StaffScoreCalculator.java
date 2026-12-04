package com.homeservice.service;

import com.homeservice.entity.enums.ScoreLevel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 服务人员评分纯函数计算器。
 *
 * <p>约束：不注入 Repository、不访问数据库、不读环境变量或配置文件。
 * 所有权重、先验参数、成交封顶、等级阈值均由调用方通过 {@link RankingConfig} 传入。</p>
 *
 * <p>五维度加权模型（五个权重合计为 1）：</p>
 * <pre>
 * 服务评分 = 100 × 贝叶斯评分 / 5
 * 成交活跃 = 100 × min(成交单量, 成交封顶) / 成交封顶
 * 资质认证 = 资质分（0-100）
 * 取消控制 = 100 × (1 - 取消率)
 * 举报控制 = max(0, 100 - 每次举报扣分 × 举报成立次数)
 *
 * score = w_评分 × 服务评分
 *       + w_成交 × 成交活跃
 *       + w_资质 × 资质认证
 *       + w_取消 × 取消控制
 *       + w_举报 × 举报控制
 * </pre>
 *
 * <p>口径：成交 = 已完成订单（COMPLETED），取消 = CANCELLED；
 * 取消率 = 取消 / (成交 + 取消)。举报成立每次固定扣 `report_penalty` 分（默认 5），
 * 扣到举报控制为 0 为止；`penalty` 字段返回取消扣分与举报扣分的原始值之和。</p>
 */
public final class StaffScoreCalculator {

    private StaffScoreCalculator() {
    }

    /**
     * 计算服务人员得分。
     *
     * @param stats  服务人员统计数据；为空时按全零处理
     * @param config 排名参数；必须由调用方从 ranking_config 组装，不能为空
     * @return 分数、等级、分项明细和处罚分
     */
    public static ScoreResult calcScore(StaffStats stats, RankingConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("ranking config 不能为空");
        }
        StaffStats safeStats = stats == null ? StaffStats.empty() : stats;

        int completed = Math.max(0, safeStats.completedOrders());
        int cancelled = Math.max(0, safeStats.cancelledOrders());
        double reviewCount = Math.max(0, safeStats.reviewCount());
        int reportCount = Math.max(0, safeStats.reportCount());
        double ratingSum = nonNegative(safeStats.ratingSum());
        double qualification = clamp(safeStats.qualificationScore(), 0, 100);

        int priorCount = Math.max(0, config.ratingPriorCount());
        double priorMean = clamp(config.ratingPriorMean(), 0, 5);
        double bayesRating;
        if (priorCount + reviewCount <= 0) {
            bayesRating = priorMean;
        } else {
            bayesRating = (priorCount * priorMean + ratingSum) / (priorCount + reviewCount);
        }
        bayesRating = clamp(bayesRating, 0, 5);

        double ratingDimension = bayesRating / 5 * 100;

        int volumeCap = Math.max(1, config.volumeCap());
        double volumeDimension = Math.min(completed, volumeCap) / (double) volumeCap * 100;

        double qualificationDimension = qualification;

        int totalOrders = completed + cancelled;
        double cancellationRate = totalOrders == 0 ? 0 : (double) cancelled / totalOrders;
        double cancellationDimension = (1 - cancellationRate) * 100;

        // 举报控制：每次举报成立固定扣 reportPenaltyPerReport 分，扣到 0 为止。
        double reportPenalty = Math.min(100, Math.max(0, config.reportPenaltyPerReport()) * reportCount);
        double reportDimension = Math.max(0, 100 - reportPenalty);
        double reportRate = completed == 0 ? 0 : Math.min(1.0, (double) reportCount / completed);

        double wRating = clamp(config.weightRating(), 0, 1);
        double wVolume = clamp(config.weightVolume(), 0, 1);
        double wQualification = clamp(config.weightQualification(), 0, 1);
        double wCancellation = clamp(config.weightCancellation(), 0, 1);
        double wReport = clamp(config.weightReport(), 0, 1);

        double ratingScore = wRating * ratingDimension;
        double volumeScore = wVolume * volumeDimension;
        double qualificationScore = wQualification * qualificationDimension;
        double cancellationScore = wCancellation * cancellationDimension;
        double reportScore = wReport * reportDimension;

        double cancellationPenalty = wCancellation * cancellationRate * 100;
        double penalty = cancellationPenalty + reportPenalty;

        double rawScore = ratingScore + volumeScore + qualificationScore + cancellationScore + reportScore;
        double finalScore = clamp(rawScore, 0, 100);

        BigDecimal score = BigDecimal.valueOf(finalScore).setScale(1, RoundingMode.HALF_UP);
        BigDecimal penaltyValue = BigDecimal.valueOf(penalty).setScale(1, RoundingMode.HALF_UP);
        ScoreLevel level = resolveLevel(score, config);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("bayesRating", round2(bayesRating));
        detail.put("ratingScore", round2(ratingScore));
        detail.put("volumeScore", round2(volumeScore));
        detail.put("qualificationScore", round2(qualificationScore));
        detail.put("cancellationScore", round2(cancellationScore));
        detail.put("reportScore", round2(reportScore));
        detail.put("completedOrders", completed);
        detail.put("cancelledOrders", cancelled);
        detail.put("cancellationRate", round2(cancellationRate));
        detail.put("cancellationPenalty", round2(cancellationPenalty));
        detail.put("reportCount", reportCount);
        detail.put("reportRate", round2(reportRate));
        detail.put("reportPenalty", round2(reportPenalty));
        detail.put("rawScore", round2(rawScore));

        return new ScoreResult(score, level, Collections.unmodifiableMap(detail), penaltyValue);
    }

    private static ScoreLevel resolveLevel(BigDecimal score, RankingConfig config) {
        double value = score.doubleValue();
        if (value >= config.levelExcellentThreshold()) {
            return ScoreLevel.EXCELLENT;
        }
        if (value >= config.levelGoodThreshold()) {
            return ScoreLevel.GOOD;
        }
        if (value >= config.levelPassThreshold()) {
            return ScoreLevel.PASS;
        }
        return ScoreLevel.IMPROVING;
    }

    private static BigDecimal round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private static double nonNegative(double value) {
        if (!Double.isFinite(value) || value < 0) {
            return 0;
        }
        return value;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    /** 计算输入：成交、取消、评价、资质与举报统计。 */
    public record StaffStats(
            int completedOrders,
            int cancelledOrders,
            /** 计入排名的评价权重和；新注册客户评价按 0.5 权重，因此为小数。 */
            double reviewCount,
            double ratingSum,
            double qualificationScore,
            int reportCount
    ) {

        public static StaffStats empty() {
            return new StaffStats(0, 0, 0, 0, 0, 0);
        }

        /**
         * 便于测试/调用方按平均分构造。
         *
         * @param averageRating 平均评分 0–5；内部换算为 ratingSum
         */
        public static StaffStats of(int completedOrders, int cancelledOrders, double reviewCount,
                                    double averageRating, double qualificationScore, int reportCount) {
            return new StaffStats(completedOrders, cancelledOrders, reviewCount,
                    averageRating * Math.max(0, reviewCount), qualificationScore, reportCount);
        }
    }

    /**
     * 排名参数。五个维度权重合计为 1；先验、封顶与等级阈值同样由调用方传入，
     * 推荐从 ranking_config 表组装，不在计算器内写死。
     */
    public record RankingConfig(
            double weightRating,
            double weightVolume,
            double weightQualification,
            double weightCancellation,
            double weightReport,
            double ratingPriorMean,
            int ratingPriorCount,
            int volumeCap,
            /** 每次举报成立扣减的原始分（未加权）。 */
            double reportPenaltyPerReport,
            int levelExcellentThreshold,
            int levelGoodThreshold,
            int levelPassThreshold
    ) {
    }

    /** 计算结果：score 保留 1 位小数；penalty 为取消扣分与举报扣分之和。 */
    public record ScoreResult(
            BigDecimal score,
            ScoreLevel level,
            Map<String, Object> detail,
            BigDecimal penalty
    ) {
    }
}
