package com.homeservice.dto.request;

import com.homeservice.entity.enums.CompensationType;
import com.homeservice.entity.enums.ComplaintStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 客服处理投诉：必须给出解决方案，并记录补偿方式与金额（红包 / 优惠券）。
 *
 * <p>处理结果只允许 PROCESSING / RESOLVED / CLOSED。</p>
 */
public record ComplaintHandleRequest(
        @NotNull(message = "处理结果不能为空")
        ComplaintStatus status,

        @NotBlank(message = "解决方案不能为空")
        @Size(max = 500, message = "解决方案长度不能超过 500")
        String solution,

        @NotNull(message = "补偿方式不能为空")
        CompensationType compensationType,

        /** 补偿金额（分）；红包 / 优惠券补偿时必须大于 0。 */
        Long compensationAmountFen
) {
}
