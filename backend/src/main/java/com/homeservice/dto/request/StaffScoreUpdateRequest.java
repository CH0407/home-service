package com.homeservice.dto.request;

import tools.jackson.databind.JsonNode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** 管理员手工调整服务人员排名得分。 */
public record StaffScoreUpdateRequest(
        @NotNull(message = "得分不能为空")
        @DecimalMin(value = "0.00", message = "得分不能小于 0")
        @DecimalMax(value = "100.00", message = "得分不能大于 100")
        BigDecimal score,

        /** 分项明细，必须是合法 JSON；可为空。 */
        JsonNode detailJson,

        Boolean frozen,

        @NotBlank(message = "变更原因不能为空")
        @Size(max = 255, message = "变更原因长度不能超过 255")
        String reason
) {
}
