package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 服务人员对评价发起举报。 */
public record ReportCreateRequest(
        @NotBlank(message = "举报理由不能为空")
        @Size(max = 500, message = "举报理由长度不能超过 500")
        String reason
) {
}
