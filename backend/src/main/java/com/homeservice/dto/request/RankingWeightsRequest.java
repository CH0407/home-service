package com.homeservice.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 五维度权重调整请求。
 *
 * <p>五项权重取值范围 0–1，合计必须等于 1（允许 1e-6 浮点误差）。</p>
 */
public record RankingWeightsRequest(
        @NotNull(message = "服务评分权重不能为空")
        @DecimalMin(value = "0.0", message = "服务评分权重不能小于 0")
        @DecimalMax(value = "1.0", message = "服务评分权重不能大于 1")
        BigDecimal weightRating,

        @NotNull(message = "成交活跃权重不能为空")
        @DecimalMin(value = "0.0", message = "成交活跃权重不能小于 0")
        @DecimalMax(value = "1.0", message = "成交活跃权重不能大于 1")
        BigDecimal weightVolume,

        @NotNull(message = "资质认证权重不能为空")
        @DecimalMin(value = "0.0", message = "资质认证权重不能小于 0")
        @DecimalMax(value = "1.0", message = "资质认证权重不能大于 1")
        BigDecimal weightQualification,

        @NotNull(message = "取消控制权重不能为空")
        @DecimalMin(value = "0.0", message = "取消控制权重不能小于 0")
        @DecimalMax(value = "1.0", message = "取消控制权重不能大于 1")
        BigDecimal weightCancellation,

        @NotNull(message = "举报控制权重不能为空")
        @DecimalMin(value = "0.0", message = "举报控制权重不能小于 0")
        @DecimalMax(value = "1.0", message = "举报控制权重不能大于 1")
        BigDecimal weightReport
) {
}
