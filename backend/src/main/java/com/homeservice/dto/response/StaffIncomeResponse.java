package com.homeservice.dto.response;

import com.homeservice.entity.StaffIncomeRecord;
import com.homeservice.entity.enums.IncomeStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 服务人员收入明细响应。 */
public record StaffIncomeResponse(
        Long id,
        Long staffId,
        Long orderId,
        String orderNo,
        Long grossAmountFen,
        BigDecimal commissionRate,
        Long commissionFen,
        Long netAmountFen,
        LocalDate settleDate,
        IncomeStatus status,
        LocalDateTime settledAt,
        String payoutMethod,
        String payoutReference
) {

    public static StaffIncomeResponse from(StaffIncomeRecord record) {
        return new StaffIncomeResponse(record.getId(), record.getStaffId(), record.getOrderId(),
                record.getOrderNo(), record.getGrossAmountFen(), record.getCommissionRate(),
                record.getCommissionFen(), record.getNetAmountFen(), record.getSettleDate(),
                record.getStatus(), record.getSettledAt(), record.getPayoutMethod(), record.getPayoutReference());
    }
}
