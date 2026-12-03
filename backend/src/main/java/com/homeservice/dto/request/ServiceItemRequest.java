package com.homeservice.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 服务项目新增/修改请求。 */
public record ServiceItemRequest(
        @NotNull(message = "分类不能为空")
        Long categoryId,

        @NotBlank(message = "项目名称不能为空")
        @Size(max = 100, message = "项目名称长度不能超过 100")
        String name,

        @Size(max = 255, message = "项目卖点长度不能超过 255")
        String summary,

        @NotNull(message = "单价不能为空")
        @Min(value = 0, message = "单价不能为负数")
        Integer priceFen,

        @NotBlank(message = "计价单位不能为空")
        @Size(max = 20, message = "计价单位长度不能超过 20")
        String unit,

        @Min(value = 0, message = "服务时长不能为负数")
        Integer durationMinutes,

        String description,

        @Size(max = 255, message = "封面地址长度不能超过 255")
        String coverUrl
) {
}
