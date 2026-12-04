package com.homeservice.dto.response;

import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffProfile;

import java.time.LocalDateTime;

/** 服务人员认证档案响应。 */
public record StaffProfileResponse(
        Long userId,
        Long staffId,
        String name,
        String phone,
        String serviceType,
        Boolean identityVerified,
        Boolean qualificationVerified,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static StaffProfileResponse of(Staff staff, StaffProfile profile) {
        return new StaffProfileResponse(
                staff != null ? staff.getUserId() : (profile == null ? null : profile.getUserId()),
                staff == null ? null : staff.getId(),
                staff == null ? null : staff.getName(),
                staff == null ? null : staff.getPhone(),
                staff == null ? null : staff.getServiceType(),
                profile != null && Boolean.TRUE.equals(profile.getIdentityVerified()),
                profile != null && Boolean.TRUE.equals(profile.getQualificationVerified()),
                profile == null ? null : profile.getCreatedAt(),
                profile == null ? null : profile.getUpdatedAt());
    }
}
