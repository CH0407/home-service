package com.homeservice.dto.response;

import com.homeservice.entity.StaffSchedule;

import java.time.LocalDate;
import java.time.LocalTime;

/** 排班响应。 */
public record StaffScheduleResponse(
        Long id,
        Long staffId,
        String staffName,
        LocalDate workDate,
        LocalTime startTime,
        LocalTime endTime
) {

    public static StaffScheduleResponse from(StaffSchedule schedule) {
        return from(schedule, null);
    }

    public static StaffScheduleResponse from(StaffSchedule schedule, String staffName) {
        return new StaffScheduleResponse(schedule.getId(), schedule.getStaffId(), staffName,
                schedule.getWorkDate(), schedule.getStartTime(), schedule.getEndTime());
    }
}
