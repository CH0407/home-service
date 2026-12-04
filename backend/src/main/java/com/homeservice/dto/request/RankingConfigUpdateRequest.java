package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 管理员更新排名参数。 */
public record RankingConfigUpdateRequest(
        @NotBlank(message = "配置值不能为空")
        @Size(max = 255, message = "配置值长度不能超过 255")
        String configValue
) {
}
