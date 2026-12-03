package com.homeservice.dto.response;

import java.util.List;

/** 管理端订单详情：订单 + 支付记录 + 退款记录（docs/05 第 56 行）。 */
public record AdminOrderDetailResponse(
        OrderResponse order,
        List<PaymentResponse> payments,
        List<RefundResponse> refunds
) {
}
