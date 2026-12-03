package com.homeservice.entity;

import com.homeservice.entity.enums.RefundStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 退款单（表 order_refund）。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "order_refund")
public class OrderRefund extends BaseEntity {

    @Column(name = "refund_no", nullable = false, length = 40)
    private String refundNo;

    @Column(name = "payment_id", nullable = false)
    private Long paymentId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    /** 退款金额，单位：分。 */
    @Column(name = "amount_fen", nullable = false)
    private Long amountFen;

    @Column(name = "reason", nullable = false, length = 200)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RefundStatus status = RefundStatus.PROCESSING;

    @Column(name = "operator_id")
    private Long operatorId;

    @Column(name = "external_refund_no", length = 64)
    private String externalRefundNo;

    @Column(name = "fail_reason", length = 200)
    private String failReason;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;
}
