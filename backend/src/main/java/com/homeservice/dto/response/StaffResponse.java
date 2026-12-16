package com.homeservice.dto.response;

import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.entity.enums.StaffStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 服务人员响应。rank 等级只用于公开展示，不返回原始分数。 */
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
        String intro,
        ScoreLevel level,
        String levelLabel
) {

    public static StaffResponse from(Staff staff) {
        return from(staff, null);
    }

    public static StaffResponse from(Staff staff, StaffScore score) {
        ScoreLevel level = score == null || Boolean.TRUE.equals(score.getFrozen()) ? null : score.getLevel();
        return new StaffResponse(staff.getId(), staff.getUserId(), staff.getName(), staff.getGender(),
                staff.getPhone(), staff.getServiceType(), staff.getYearsOfExperience(), staff.getRating(),
                staff.getServedCount(), staff.getStatus(), staff.getBlockedFlag(), staff.getBlockedReason(),
                staff.getHireDate(), staff.getIntro(), level, level == null ? null : level.label());
    }
}
