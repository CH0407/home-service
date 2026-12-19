package com.homeservice.payment;

import com.homeservice.entity.enums.PaymentChannel;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 本地联调用的模拟支付网关：创建即成功，交易号带 MOCK- 前缀便于区分。 */
@Component
@Profile({"dev", "test"})
public class MockPaymentGateway implements PaymentGateway {

    private static final String TRADE_NO_PREFIX = "MOCK-";

    @Override
    public PaymentChannel channel() {
        return PaymentChannel.MOCK;
    }

    @Override
    public PaymentGatewayResult create(String paymentNo, long amountFen) {
        return PaymentGatewayResult.success(TRADE_NO_PREFIX + paymentNo);
    }
}
