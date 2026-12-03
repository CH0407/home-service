package com.homeservice.entity;

import com.homeservice.entity.enums.Gender;
import com.homeservice.entity.enums.StaffStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 服务人员档案（表 staff），一个账号最多一份。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "staff")
public class Staff extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false, length = 10)
    private Gender gender = Gender.UNKNOWN;

    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    /** 技能/服务类型标签，如「保洁,家电清洗」。 */
    @Column(name = "service_type", nullable = false, length = 100)
    private String serviceType;

    @Column(name = "years_of_experience")
    private Integer yearsOfExperience;

    /** 评分缓存 0.00-5.00。 */
    @Column(name = "rating", precision = 3, scale = 2)
    private BigDecimal rating;

    @Column(name = "served_count", nullable = false)
    private Integer servedCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StaffStatus status = StaffStatus.PENDING_REVIEW;

    @Column(name = "blocked_flag", nullable = false)
    private Boolean blockedFlag = Boolean.FALSE;

    @Column(name = "blocked_reason", length = 200)
    private String blockedReason;

    @Column(name = "hire_date")
    private LocalDate hireDate;

    @Column(name = "intro", length = 500)
    private String intro;
}
