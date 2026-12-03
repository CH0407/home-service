package com.homeservice.entity;

import com.homeservice.entity.enums.PaymentChannel;
import com.homeservice.entity.enums.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 支付单（表 order_payment）；一个订单允许多次支付尝试。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "order_payment")
public class OrderPayment extends BaseEntity {

    @Column(name = "payment_no", nullable = false, length = 40)
    private String paymentNo;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private PaymentChannel channel;

    /** 支付金额，单位：分。 */
    @Column(name = "amount_fen", nullable = false)
    private Long amountFen;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    /** 渠道交易号；与 channel 组成唯一索引，用于回调幂等（EX-04）。 */
    @Column(name = "external_trade_no", length = 64)
    private String externalTradeNo;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "fail_reason", length = 200)
    private String failReason;

    /** 数据库生成列：status='SUCCESS' 时为 order_id，用于同一订单最多一笔成功支付。 */
    @Column(name = "success_order_key", insertable = false, updatable = false)
    private Long successOrderKey;
}
