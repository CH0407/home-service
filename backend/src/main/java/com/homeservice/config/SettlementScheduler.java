package com.homeservice.config;

import com.homeservice.service.StaffIncomeService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** 每日 02:00 生成前一日完成订单的 T+1 结算明细（平台抽成按参数中心配置）。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class SettlementScheduler {

    private static final Logger log = LoggerFactory.getLogger(SettlementScheduler.class);

    private final StaffIncomeService incomeService;

    @Scheduled(cron = "0 0 2 * * ?")
    public void settleDaily() {
        try {
            int created = incomeService.settleCompletedOrders(LocalDate.now().minusDays(1));
            log.info("[SettlementScheduler] T+1 结算完成，新增明细 {} 条", created);
        } catch (RuntimeException ex) {
            log.error("[SettlementScheduler] T+1 结算失败：{}", ex.getMessage(), ex);
        }
    }
}
