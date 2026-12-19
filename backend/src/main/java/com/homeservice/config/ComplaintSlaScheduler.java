package com.homeservice.config;

import com.homeservice.service.ComplaintService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 投诉工单 24 小时首次响应 SLA：12 小时提醒，超时升级给超级管理员。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class ComplaintSlaScheduler {

    private static final Logger log = LoggerFactory.getLogger(ComplaintSlaScheduler.class);

    private final ComplaintService complaintService;

    @Scheduled(fixedDelay = 600_000)
    public void processResponseDeadlines() {
        int[] result = complaintService.processResponseSla();
        if (result[0] > 0 || result[1] > 0) {
            log.info("[ComplaintSLA] 即将超时提醒 {} 条，超时升级 {} 条", result[0], result[1]);
        }
    }
}
