package com.homeservice.entity;

import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderAction;
import com.homeservice.entity.enums.OrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 订单轨迹（表 order_operation_log）；只追加，不更新、不删除。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "order_operation_log")
public class OrderOperationLog extends BaseEntity {

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 30)
    private OrderAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private OrderStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 20)
    private OrderStatus toStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "operator_type", nullable = false, length = 20)
    private OperatorType operatorType;

    @Column(name = "operator_id")
    private Long operatorId;

    @Column(name = "old_service_start_at")
    private LocalDateTime oldServiceStartAt;

    @Column(name = "new_service_start_at")
    private LocalDateTime newServiceStartAt;

    /** 改派前人员（历史快照，不建外键）。 */
    @Column(name = "old_staff_id")
    private Long oldStaffId;

    /** 改派后人员（历史快照，不建外键）。 */
    @Column(name = "new_staff_id")
    private Long newStaffId;

    @Column(name = "reason", length = 200)
    private String reason;
}
