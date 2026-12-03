package com.homeservice.config;

import com.homeservice.service.ServiceOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 订单确认超时扫描：每 10 分钟取消超过 48 小时仍待确认的订单（EX-01）。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class OrderTimeoutScheduler {

    private final ServiceOrderService orderService;

    @Scheduled(fixedRate = 600_000)
    public void cancelTimeoutOrders() {
        orderService.cancelTimedOutOrders();
    }
}
