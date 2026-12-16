package com.homeservice.payment;

/** 渠道下单结果：success=false 时写入 failReason，支付单置为 FAILED。 */
public record PaymentGatewayResult(boolean success, String externalTradeNo, String failReason) {

    public static PaymentGatewayResult success(String externalTradeNo) {
        return new PaymentGatewayResult(true, externalTradeNo, null);
    }

    public static PaymentGatewayResult failed(String failReason) {
        return new PaymentGatewayResult(false, null, failReason);
    }
}
