package com.homeservice.dto.response;

import com.homeservice.entity.StaffApplication;
import com.homeservice.entity.enums.ApplicationStatus;
import com.homeservice.entity.enums.Gender;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 入驻申请响应；身份证号一律脱敏。 */
public record StaffApplicationResponse(
        Long id,
        Long userId,
        String name,
        Gender gender,
        String phone,
        String idCardMasked,
        String serviceType,
        Integer yearsOfExperience,
        String intro,
        String qualifications,
        String credentialFiles,
        LocalDate credentialExpireAt,
        ApplicationStatus status,
        Long reviewerId,
        LocalDateTime reviewedAt,
        String reviewNote,
        LocalDateTime submittedAt
) {

    public static StaffApplicationResponse from(StaffApplication application, String plainIdCard) {
        return new StaffApplicationResponse(application.getId(), application.getUserId(), application.getName(),
                application.getGender(), application.getPhone(), maskIdCard(plainIdCard),
                application.getServiceType(), application.getYearsOfExperience(), application.getIntro(),
                application.getQualifications(), application.getCredentialFiles(),
                application.getCredentialExpireAt(), application.getStatus(), application.getReviewerId(),
                application.getReviewedAt(), application.getReviewNote(), application.getSubmittedAt());
    }

    private static String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 8) {
            return "****";
        }
        int keep = 4;
        return idCard.substring(0, keep) + "*".repeat(idCard.length() - keep * 2)
                + idCard.substring(idCard.length() - keep);
    }
}
