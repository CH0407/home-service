package com.homeservice.entity.enums;

/** order_payment.channel：支付渠道。 */
public enum PaymentChannel {
    /** 微信支付。 */
    WECHAT,
    /** 支付宝。 */
    ALIPAY,
    /** 本地联调用的模拟支付。 */
    MOCK
}
