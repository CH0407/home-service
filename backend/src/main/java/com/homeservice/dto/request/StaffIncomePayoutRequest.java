package com.homeservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 管理员登记线下打款，不调用第三方转账。 */
public record StaffIncomePayoutRequest(
        @NotBlank(message = "打款方式不能为空")
        @Size(max = 30, message = "打款方式长度不能超过 30")
        String payoutMethod,

        @NotBlank(message = "打款流水号不能为空")
        @Size(max = 100, message = "打款流水号长度不能超过 100")
        String payoutReference
) {
}
