package com.homeservice.dto.response;

/** 取消订单试算结果。 */
public record CancelQuoteResponse(
        boolean cancellable,
        int cancelFeeFen,
        long refundableFen,
        String rule
) {
}
