package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 用户地址簿（表 user_address）。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "user_address")
public class UserAddress extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "contact_name", nullable = false, length = 50)
    private String contactName;

    @Column(name = "contact_phone", nullable = false, length = 20)
    private String contactPhone;

    /** 省市区文本。 */
    @Column(name = "region", nullable = false, length = 100)
    private String region;

    /** 门牌号等详细地址。 */
    @Column(name = "detail", nullable = false, length = 200)
    private String detail;

    @Column(name = "is_default", nullable = false)
    private Boolean isDefault = Boolean.FALSE;

    @Column(name = "remark", length = 200)
    private String remark;
}
