package com.homeservice.dto.request;

import jakarta.validation.constraints.Size;

/** 审核请求；驳回时 note 必填，由 service 校验。 */
public record ReviewRequest(
        @Size(max = 500, message = "审核备注长度不能超过 500")
        String note
) {
}
