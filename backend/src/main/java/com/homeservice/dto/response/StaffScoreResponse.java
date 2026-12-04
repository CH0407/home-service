package com.homeservice.dto.response;

import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.ScoreLevel;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 服务人员排名得分响应。 */
public record StaffScoreResponse(
        Long userId,
        String staffName,
        BigDecimal score,
        ScoreLevel level,
        String detailJson,
        Boolean frozen,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static StaffScoreResponse of(StaffScore score, Staff staff) {
        return new StaffScoreResponse(
                score.getUserId(),
                staff == null ? null : staff.getName(),
                score.getScore(),
                score.getLevel(),
                score.getDetailJson(),
                score.getFrozen(),
                score.getCreatedAt(),
                score.getUpdatedAt());
    }

    /** 尚未生成得分时的默认视图。 */
    public static StaffScoreResponse empty(Long userId, Staff staff) {
        return new StaffScoreResponse(
                userId,
                staff == null ? null : staff.getName(),
                BigDecimal.ZERO,
                ScoreLevel.IMPROVING,
                null,
                Boolean.FALSE,
                null,
                null);
    }
}
