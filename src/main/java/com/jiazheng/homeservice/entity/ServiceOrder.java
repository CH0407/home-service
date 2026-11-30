package com.jiazheng.homeservice.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户订单实体（表名 service_order，避免与 SQL 关键字 order 冲突）
 */
@Getter
@Setter
@Entity
@Table(name = "service_order")
public class ServiceOrder {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 订单编号（系统自动生成） */
    @Column(nullable = false, unique = true, length = 40)
    private String orderNo;

    /** 客户姓名 */
    @NotBlank(message = "客户姓名不能为空")
    @Column(nullable = false, length = 50)
    private String customerName;

    /** 客户联系电话 */
    @NotBlank(message = "客户电话不能为空")
    @Column(nullable = false, length = 20)
    private String customerPhone;

    /** 服务项目（由控制器根据 itemId 校验并赋值） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "item_id", nullable = false)
    private ServiceItem item;

    /** 服务人员（可暂不指定） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "staff_id")
    private Staff staff;

    /** 下单时间 */
    @Column(nullable = false)
    private LocalDateTime orderTime;

    /** 预约上门服务时间 */
    @NotNull(message = "请选择服务时间")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    @Column(nullable = false)
    private LocalDateTime serviceTime;

    /** 服务地址 */
    @NotBlank(message = "服务地址不能为空")
    @Column(nullable = false, length = 255)
    private String address;

    /** 服务数量 */
    @Min(value = 1, message = "数量至少为 1")
    @Column(nullable = false)
    private Integer quantity = 1;

    /** 订单总金额（= 单价 × 数量，系统自动计算） */
    @Column(precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /** 订单状态：待服务 / 服务中 / 已完成 / 已取消 */
    @Column(nullable = false, length = 20)
    private String status = "待服务";

    /** 备注 */
    @Column(length = 500)
    private String remark;
}