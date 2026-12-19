package com.homeservice.entity;

import com.homeservice.entity.enums.CompensationType;
import com.homeservice.entity.enums.ComplaintStatus;
import com.homeservice.entity.enums.ComplaintType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 投诉工单（表 complaints）：客户对已完成订单的售后反馈，客服给出解决方案与补偿方式。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "complaints")
public class Complaint extends BaseEntity {

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    /** 投诉人（客户账号）。 */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 被投诉服务人员快照，订单后续改派不影响本字段。 */
    @Column(name = "staff_id")
    private Long staffId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private ComplaintType type;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    /** 证据图片 URL 列表（JSON 数组，最多 3 张）。 */
    @Column(name = "images", length = 1000)
    private String images;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ComplaintStatus status = ComplaintStatus.PENDING;

    /** 客服解决方案，处理时必填。 */
    @Column(name = "solution", length = 500)
    private String solution;

    @Enumerated(EnumType.STRING)
    @Column(name = "compensation_type", nullable = false, length = 20)
    private CompensationType compensationType = CompensationType.NONE;

    /** 补偿金额（分）。 */
    @Column(name = "compensation_amount_fen", nullable = false)
    private Long compensationAmountFen = 0L;

    @Column(name = "handler_id")
    private Long handlerId;

    /** 当前负责客服；首次处理时认领，便于超时提醒和升级。 */
    @Column(name = "assignee_id")
    private Long assigneeId;

    @Column(name = "response_due_at")
    private LocalDateTime responseDueAt;

    @Column(name = "first_responded_at")
    private LocalDateTime firstRespondedAt;

    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Column(name = "escalated_at")
    private LocalDateTime escalatedAt;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;
}
