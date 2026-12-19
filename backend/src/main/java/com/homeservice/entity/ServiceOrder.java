package com.homeservice.entity;

import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 订单主表（表 service_order）。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "service_order")
public class ServiceOrder extends BaseEntity {

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "staff_id")
    private Long staffId;

    @Column(name = "address_id")
    private Long addressId;

    @Column(name = "contact_name", nullable = false, length = 50)
    private String contactName;

    @Column(name = "contact_phone", nullable = false, length = 20)
    private String contactPhone;

    @Column(name = "address_text", nullable = false, length = 255)
    private String addressText;

    @Column(name = "item_name_snapshot", nullable = false, length = 100)
    private String itemNameSnapshot;

    /** 下单时单价快照，单位：分。 */
    @Column(name = "unit_price_fen", nullable = false)
    private Integer unitPriceFen;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    /** 应付总额，单位：分。 */
    @Column(name = "total_amount_fen", nullable = false)
    private Long totalAmountFen;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING_CONFIRM;

    @Column(name = "service_start_at", nullable = false)
    private LocalDateTime serviceStartAt;

    @Column(name = "service_end_at")
    private LocalDateTime serviceEndAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "offer_expires_at")
    private LocalDateTime offerExpiresAt;

    /** 开始服务时间：进入「服务中」时写入。 */
    @Column(name = "started_at")
    private LocalDateTime startedAt;

    /** 开始服务现场照片 URL 列表（JSON 数组，1-3 张）。 */
    @Column(name = "service_photos", length = 1000)
    private String servicePhotos;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "completion_submitted_at")
    private LocalDateTime completionSubmittedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancelled_by", length = 20)
    private OperatorType cancelledBy;

    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    /** 取消费，单位：分。 */
    @Column(name = "cancel_fee_fen", nullable = false)
    private Integer cancelFeeFen = 0;

    /** 已退款金额摘要，单位：分；明细以 order_refund 为准。 */
    @Column(name = "refunded_fen", nullable = false)
    private Long refundedFen = 0L;

    @Column(name = "remark", length = 500)
    private String remark;

    /** 乐观锁，防止状态流转并发覆盖。 */
    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    /** 数据库生成列：status='CONFIRMED' 时为「项目 + 30 分钟时间片」，否则 NULL。 */
    @Column(name = "confirmed_item_slot_key", insertable = false, updatable = false, length = 64)
    private String confirmedItemSlotKey;

    /** 数据库生成列：status='CONFIRMED' 且已派单时为「人员 + 30 分钟时间片」，否则 NULL。 */
    @Column(name = "confirmed_staff_slot_key", insertable = false, updatable = false, length = 64)
    private String confirmedStaffSlotKey;
}
