package com.homeservice.config;

import com.homeservice.service.ServiceOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 每分钟扫描接单后超时未支付订单，取消并释放服务人员。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class PaymentTimeoutScheduler {

    private final ServiceOrderService orderService;

    @Scheduled(fixedDelay = 60_000)
    public void cancelExpiredUnpaidOrders() {
        orderService.cancelExpiredUnpaidOrders();
    }
}
