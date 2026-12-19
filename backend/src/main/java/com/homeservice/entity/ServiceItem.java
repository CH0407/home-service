package com.homeservice.entity;

import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.PricingType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** 服务项目（表 service_item）；系统没有「商品」实体，交易对象就是它。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "service_item")
public class ServiceItem extends BaseEntity {

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "summary", length = 255)
    private String summary;

    /** 单价，单位：分。 */
    @Column(name = "price_fen", nullable = false)
    private Integer priceFen;

    /** 计价单位：次 / 小时 / 平方米。 */
    @Column(name = "unit", nullable = false, length = 20)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "pricing_type", nullable = false, length = 20)
    private PricingType pricingType = PricingType.FIXED;

    @Column(name = "min_quantity", nullable = false)
    private Integer minQuantity = 1;

    @Column(name = "max_quantity", nullable = false)
    private Integer maxQuantity = 5;

    /** 按面积计价时，每名服务人员每小时可处理的平方米数。 */
    @Column(name = "area_per_hour")
    private Integer areaPerHour;

    /** 按件计价时，从第二件开始每件追加的分钟数。 */
    @Column(name = "extra_duration_minutes")
    private Integer extraDurationMinutes = 0;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "cover_url", length = 255)
    private String coverUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ServiceItemStatus status = ServiceItemStatus.DRAFT;

    /** 创建草稿的服务人员；管理员直接创建的项目可为空。 */
    @Column(name = "owner_staff_id")
    private Long ownerStaffId;

    /** 最近一次审核驳回的理由。 */
    @Column(name = "reject_reason", length = 200)
    private String rejectReason;

    /** 最近一次提交审核的时间。 */
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** 最近一次审核时间。 */
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    /** 最近一次审核人账号 ID。 */
    @Column(name = "reviewed_by")
    private Long reviewedBy;

    /** 已成交量缓存，用于排序。 */
    @Column(name = "sales_count", nullable = false)
    private Integer salesCount = 0;
}
