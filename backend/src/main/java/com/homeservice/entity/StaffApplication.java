package com.homeservice.entity;

import com.homeservice.entity.enums.ApplicationStatus;
import com.homeservice.entity.enums.Gender;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 入驻申请（表 staff_application）。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "staff_application")
public class StaffApplication extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false, length = 10)
    private Gender gender = Gender.UNKNOWN;

    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    /** 身份证号，AES-GCM 加密存储（历史明文兼容），展示需脱敏。 */
    @Column(name = "id_card", nullable = false, length = 255)
    private String idCard;

    @Column(name = "service_type", nullable = false, length = 100)
    private String serviceType;

    @Column(name = "years_of_experience")
    private Integer yearsOfExperience;

    @Column(name = "intro", length = 500)
    private String intro;

    @Column(name = "qualifications", nullable = false, length = 500)
    private String qualifications;

    /** 证照文件 URL 列表（JSON 数组）。 */
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "credential_files", columnDefinition = "text")
    private String credentialFiles;

    @Column(name = "credential_expire_at")
    private LocalDate credentialExpireAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ApplicationStatus status = ApplicationStatus.PENDING;

    @Column(name = "reviewer_id")
    private Long reviewerId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    /** 乐观锁，防止并发重复审核（EX-03）。 */
    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @PrePersist
    void onSubmit() {
        if (submittedAt == null) {
            submittedAt = LocalDateTime.now();
        }
    }
}
