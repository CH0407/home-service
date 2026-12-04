package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 服务人员认证档案（表 staff_profiles），一个账号最多一份。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "staff_profiles")
public class StaffProfile extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 身份认证：0 未认证，1 已认证。 */
    @Column(name = "identity_verified", nullable = false)
    private Boolean identityVerified = Boolean.FALSE;

    /** 从业资质认证：0 未认证，1 已认证。 */
    @Column(name = "qualification_verified", nullable = false)
    private Boolean qualificationVerified = Boolean.FALSE;
}
