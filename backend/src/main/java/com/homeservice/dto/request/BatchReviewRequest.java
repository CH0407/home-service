package com.homeservice.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 批量审核请求。 */
public record BatchReviewRequest(
        @NotEmpty(message = "申请 ID 列表不能为空")
        List<Long> ids,

        @Size(max = 500, message = "审核备注长度不能超过 500")
        String note
) {
}
