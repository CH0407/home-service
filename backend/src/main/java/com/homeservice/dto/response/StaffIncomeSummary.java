package com.homeservice.dto.response;

/** 结算明细汇总：管理端财务口径，单位均为分。 */
public record StaffIncomeSummary(
        long grossTotalFen,
        long commissionTotalFen,
        long netTotalFen,
        long recordCount
) {
}
