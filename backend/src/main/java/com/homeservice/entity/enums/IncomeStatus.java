package com.homeservice.entity.enums;

/** staff_income_records.status：结算状态。 */
public enum IncomeStatus {
    /** 已生成结算单，等待出款（微信商家转账待接入）。 */
    PENDING,
    /** 已出款。 */
    SETTLED
}
