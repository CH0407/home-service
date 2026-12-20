package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 投诉补偿优惠券（表 user_coupon）。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "user_coupon")
public class UserCoupon extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "complaint_id", nullable = false)
    private Long complaintId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "amount_fen", nullable = false)
    private Long amountFen;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ISSUED";

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;
}
