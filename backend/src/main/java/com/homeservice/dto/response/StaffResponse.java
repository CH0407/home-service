package com.homeservice.dto.response;

import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.StaffStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 服务人员响应。 */
public record StaffResponse(
        Long id,
        Long userId,
        String name,
        Gender gender,
        String phone,
        String serviceType,
        Integer yearsOfExperience,
        BigDecimal rating,
        Integer servedCount,
        StaffStatus status,
        Boolean blockedFlag,
        String blockedReason,
        LocalDate hireDate,
        String intro
) {

    public static StaffResponse from(Staff staff) {
        return new StaffResponse(staff.getId(), staff.getUserId(), staff.getName(), staff.getGender(),
                staff.getPhone(), staff.getServiceType(), staff.getYearsOfExperience(), staff.getRating(),
                staff.getServedCount(), staff.getStatus(), staff.getBlockedFlag(), staff.getBlockedReason(),
                staff.getHireDate(), staff.getIntro());
    }
}
