package com.jiazheng.homeservice.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 预约记录实体
 */
@Getter
@Setter
@Entity
@Table(name = "appointment")
public class Appointment {

    /** 主键 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 客户姓名 */
    @NotBlank(message = "客户姓名不能为空")
    @Column(nullable = false, length = 50)
    private String customerName;

    /** 客户联系电话 */
    @NotBlank(message = "客户电话不能为空")
    @Column(nullable = false, length = 20)
    private String customerPhone;

    /** 预约的服务项目（由控制器根据 itemId 校验并赋值） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "item_id", nullable = false)
    private ServiceItem item;

    /** 预约日期 */
    @NotNull(message = "请选择预约日期")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Column(nullable = false)
    private LocalDate serviceDate;

    /** 预约时间段 */
    @NotBlank(message = "请选择时间段")
    @Column(nullable = false, length = 50)
    private String timeSlot;

    /** 服务地址 */
    @NotBlank(message = "服务地址不能为空")
    @Column(nullable = false, length = 255)
    private String address;

    /** 预约备注 */
    @Column(length = 500)
    private String note;

    /** 状态：待确认 / 已确认 / 已完成 / 已取消 */
    @Column(nullable = false, length = 20)
    private String status = "待确认";

    /** 创建时间 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    @Column(nullable = false)
    private LocalDateTime createdAt;
}