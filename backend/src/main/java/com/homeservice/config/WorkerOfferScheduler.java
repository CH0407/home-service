package com.homeservice.config;

import com.homeservice.service.ServiceOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 每分钟处理超过 30 分钟未确认的接单邀请。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class WorkerOfferScheduler {

    private final ServiceOrderService orderService;

    @Scheduled(fixedDelay = 60_000)
    public void expireWorkerOffers() {
        orderService.expireWorkerOffers();
    }
}
