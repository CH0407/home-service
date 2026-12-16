package com.homeservice.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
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
        /** 内部账号 ID：仅管理端返回，公开接口置空并序列化时省略。 */
        @JsonInclude(JsonInclude.Include.NON_NULL) Long userId,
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
        return build(staff, score, true);
    }

    /** 公开接口用：不暴露内部账号 ID，手机号脱敏。 */
    public static StaffResponse fromPublic(Staff staff, StaffScore score) {
        return build(staff, score, false);
    }

    private static StaffResponse build(Staff staff, StaffScore score, boolean includeSensitive) {
        ScoreLevel level = score == null || Boolean.TRUE.equals(score.getFrozen()) ? null : score.getLevel();
        String phone = includeSensitive ? staff.getPhone() : maskPhone(staff.getPhone());
        return new StaffResponse(staff.getId(), includeSensitive ? staff.getUserId() : null, staff.getName(),
                staff.getGender(), phone, staff.getServiceType(), staff.getYearsOfExperience(),
                staff.getRating(), staff.getServedCount(), staff.getStatus(), staff.getBlockedFlag(),
                staff.getBlockedReason(), staff.getHireDate(), staff.getIntro(),
                level, level == null ? null : level.label());
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
