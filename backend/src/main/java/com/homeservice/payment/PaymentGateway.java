package com.homeservice.payment;

import com.homeservice.entity.enums.PaymentChannel;

/**
 * 支付渠道网关。
 *
 * <p>本轮只提供 {@link PaymentChannel#MOCK} 的本地实现；微信支付与支付宝在拿到商户资质与密钥后，
 * 新增实现类注册为 Bean 即可，支付单流程无需改动。</p>
 */
public interface PaymentGateway {

    /** 该网关负责的渠道。 */
    PaymentChannel channel();

    /** 向渠道发起支付；返回渠道交易号与最终状态。 */
    PaymentGatewayResult create(String paymentNo, long amountFen);
}
