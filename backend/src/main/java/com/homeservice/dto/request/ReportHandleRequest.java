package com.homeservice.dto.request;

import com.homeservice.entity.enums.ReportStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 管理员处理评价举报：只能标记成立（VALID）或不成立（INVALID）。 */
public record ReportHandleRequest(
        @NotNull(message = "处理结果不能为空")
        ReportStatus status,

        @Size(max = 500, message = "处理备注长度不能超过 500")
        String note
) {
}
