package com.homeservice.dto.response;

import com.homeservice.entity.PlatformConfig;

import java.time.LocalDateTime;

/** 平台参数响应。 */
public record PlatformConfigResponse(
        String configKey,
        String configValue,
        String valueType,
        String description,
        Long updatedBy,
        LocalDateTime updatedAt
) {

    public static PlatformConfigResponse from(PlatformConfig config) {
        return new PlatformConfigResponse(config.getConfigKey(), config.getConfigValue(), config.getValueType(),
                config.getDescription(), config.getUpdatedBy(), config.getUpdatedAt());
    }
}
