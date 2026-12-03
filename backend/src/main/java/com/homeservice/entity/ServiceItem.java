package com.homeservice.entity;

import com.homeservice.entity.enums.ServiceItemStatus;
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

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "cover_url", length = 255)
    private String coverUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ServiceItemStatus status = ServiceItemStatus.ON_SALE;

    /** 已成交量缓存，用于排序。 */
    @Column(name = "sales_count", nullable = false)
    private Integer salesCount = 0;
}
