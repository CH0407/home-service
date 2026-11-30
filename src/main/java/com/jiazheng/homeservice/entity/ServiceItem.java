package com.jiazheng.homeservice.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 服务项目实体
 */
@Getter
@Setter
@Entity
@Table(name = "service_item")
public class ServiceItem {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 项目名称 */
    @NotBlank(message = "项目名称不能为空")
    @Column(nullable = false, length = 100)
    private String name;

    /** 服务分类 */
    @NotBlank(message = "请选择服务分类")
    @Column(nullable = false, length = 50)
    private String category;

    /** 单价 */
    @NotNull(message = "单价不能为空")
    @DecimalMin(value = "0.01", message = "单价必须大于 0")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** 计价单位：次 / 小时 / 天 / 月 / 件 / 平方米 */
    @Column(length = 20)
    private String unit = "次";

    /** 单次服务时长（分钟） */
    private Integer duration;

    /** 上架状态：上架 / 下架 */
    @Column(nullable = false, length = 20)
    private String status = "上架";

    /** 服务描述 */
    @Column(columnDefinition = "TEXT")
    private String description;
}