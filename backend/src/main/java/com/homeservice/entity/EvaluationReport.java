package com.homeservice.entity;

import com.homeservice.entity.enums.ReportStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 评价举报（表 evaluation_report）：被评价服务人员对恶意/虚假评价发起举报。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "evaluation_report")
public class EvaluationReport extends BaseEntity {

    /** 被举报评价（evaluation.id）。 */
    @Column(name = "evaluation_id", nullable = false)
    private Long evaluationId;

    /** 评价所属订单（service_order.id）。 */
    @Column(name = "order_id", nullable = false)
    private Long orderId;

    /** 被评价的服务人员（staff.id）。 */
    @Column(name = "staff_id")
    private Long staffId;

    /** 举报人账号（被评价服务人员的 sys_user.id）。 */
    @Column(name = "reporter_user_id", nullable = false)
    private Long reporterUserId;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReportStatus status = ReportStatus.PENDING;

    /** 处理人账号（sys_user.id，逻辑引用）。 */
    @Column(name = "handled_by")
    private Long handledBy;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Column(name = "handle_note", length = 500)
    private String handleNote;
}
