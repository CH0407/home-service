package com.homeservice.dto.response;

import com.homeservice.entity.enums.ScoreLevel;

import java.math.BigDecimal;
import java.util.List;

/**
 * 服务人员本人查看信用分：总分、等级、五维度得分与一条改进建议。
 *
 * <p>五维度对应 {@code staff_scores.detail_json} 的分项：服务评分、成交活跃、资质认证、
 * 取消扣减、举报扣减。</p>
 */
public record MyScoreResponse(
        BigDecimal score,
        ScoreLevel level,
        String levelLabel,
        List<ScoreDimension> dimensions,
        String suggestion
) {

    /** 单个维度：value 为对总分的贡献（扣分维度为负），percent 用于进度条展示。 */
    public record ScoreDimension(
            String key,
            String label,
            BigDecimal value,
            int percent,
            boolean deduction
    ) {
    }
}
