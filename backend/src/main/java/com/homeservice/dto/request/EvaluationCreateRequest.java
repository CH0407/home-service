package com.homeservice.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 创建评价请求。 */
public record EvaluationCreateRequest(
        @NotNull(message = "评分不能为空")
        @Min(value = 1, message = "评分需在 1-5 之间")
        @Max(value = 5, message = "评分需在 1-5 之间")
        Integer rating,

        @Size(max = 500, message = "评价内容长度不能超过 500")
        String content,

        @Size(max = 9, message = "评价图片最多 9 张")
        List<@Size(max = 255, message = "图片地址长度不能超过 255") String> imageUrls,

        Boolean anonymous
) {
}
