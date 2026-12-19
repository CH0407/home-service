package com.homeservice.config;

import com.homeservice.service.ServiceOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 服务人员提交完成 24 小时后，无未结投诉则自动确认。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class CompletionConfirmationScheduler {

    private final ServiceOrderService orderService;

    @Scheduled(fixedDelay = 600_000)
    public void autoConfirm() {
        orderService.autoConfirmCompletionPendingOrders();
    }
}
