package com.homeservice.entity;

import com.homeservice.entity.enums.IncomeStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 服务人员收入明细（表 staff_income_records）：一个订单最多一条。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "staff_income_records")
public class StaffIncomeRecord extends BaseEntity {

    @Column(name = "staff_id", nullable = false)
    private Long staffId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    /** 订单金额（分）。 */
    @Column(name = "gross_amount_fen", nullable = false)
    private Long grossAmountFen;

    /** 抽成比例快照，避免后续调整比例影响历史结算。 */
    @Column(name = "commission_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal commissionRate;

    @Column(name = "commission_fen", nullable = false)
    private Long commissionFen;

    @Column(name = "net_amount_fen", nullable = false)
    private Long netAmountFen;

    /** 结算日期：服务完成日 + 1 天（T+1）。 */
    @Column(name = "settle_date", nullable = false)
    private LocalDate settleDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private IncomeStatus status = IncomeStatus.PENDING;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @Column(name = "payout_method", length = 30)
    private String payoutMethod;

    @Column(name = "payout_reference", length = 100)
    private String payoutReference;
}
