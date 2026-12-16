package com.homeservice.entity;

import com.homeservice.entity.enums.AppointmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** 预约单（表 appointment），独立于订单的平行资源。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "appointment")
public class Appointment extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 转单后生成的订单 ID（V20），未转单为空。 */
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    /** 预约创建/修改时的项目名称快照。 */
    @Column(name = "item_name_snapshot", nullable = false, length = 100)
    private String itemNameSnapshot;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "time_slot", nullable = false, length = 40)
    private String timeSlot;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AppointmentStatus status = AppointmentStatus.PENDING_CONFIRM;

    @Column(name = "customer_name", nullable = false, length = 50)
    private String customerName;

    @Column(name = "customer_phone", nullable = false, length = 20)
    private String customerPhone;

    @Column(name = "address", nullable = false, length = 255)
    private String address;

    @Column(name = "note", length = 500)
    private String note;
}
