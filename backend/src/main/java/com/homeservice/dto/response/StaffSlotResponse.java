package com.homeservice.dto.response;

import java.time.LocalDateTime;

/** 可约时段：available=false 表示该时段已被进行中订单占用。 */
public record StaffSlotResponse(
        LocalDateTime startAt,
        LocalDateTime endAt,
        boolean available
) {
}
