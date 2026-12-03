package com.homeservice.dto.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** 改约请求。 */
public record OrderRescheduleRequest(
        @NotNull(message = "新的上门时间不能为空")
        @Future(message = "上门时间必须晚于当前时间")
        LocalDateTime serviceStartAt
) {
}
