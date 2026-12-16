package com.homeservice.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/** 新增一段排班：某天 startTime – endTime 可接单。 */
public record StaffScheduleRequest(
        @NotNull(message = "排班日期不能为空")
        LocalDate workDate,

        @NotNull(message = "开始时间不能为空")
        LocalTime startTime,

        @NotNull(message = "结束时间不能为空")
        LocalTime endTime
) {
}
