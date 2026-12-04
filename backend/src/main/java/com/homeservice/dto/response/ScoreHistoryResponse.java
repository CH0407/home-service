package com.homeservice.dto.response;

import com.homeservice.entity.ScoreHistory;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 排名得分变更历史响应。 */
public record ScoreHistoryResponse(
        Long id,
        Long userId,
        BigDecimal oldScore,
        BigDecimal newScore,
        String reason,
        LocalDateTime createdAt
) {

    public static ScoreHistoryResponse from(ScoreHistory history) {
        return new ScoreHistoryResponse(
                history.getId(),
                history.getUserId(),
                history.getOldScore(),
                history.getNewScore(),
                history.getReason(),
                history.getCreatedAt());
    }
}
