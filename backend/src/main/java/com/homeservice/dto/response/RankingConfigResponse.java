package com.homeservice.dto.response;

import com.homeservice.entity.RankingConfig;

import java.time.LocalDateTime;

/** 排名参数配置响应。 */
public record RankingConfigResponse(
        String configKey,
        String configValue,
        Long updatedBy,
        LocalDateTime updatedAt
) {

    public static RankingConfigResponse from(RankingConfig config) {
        return new RankingConfigResponse(
                config.getConfigKey(),
                config.getConfigValue(),
                config.getUpdatedBy(),
                config.getUpdatedAt());
    }
}
