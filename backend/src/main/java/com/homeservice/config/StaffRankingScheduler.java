package com.homeservice.config;

import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScoreRepository;
import com.homeservice.service.StaffScoreService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 服务人员排名每日全量重算：每天凌晨 3 点校正一次，跳过 frozen = true 的人员。
 *
 * <p>逐人调用 {@link StaffScoreService#recalculate(Long, String)}，单个人失败不影响其他人。</p>
 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class StaffRankingScheduler {

    private static final Logger log = LoggerFactory.getLogger(StaffRankingScheduler.class);
    private static final String DAILY_REASON = "每日全量重算";

    private final StaffRepository staffRepository;
    private final StaffScoreRepository scoreRepository;
    private final StaffScoreService staffScoreService;

    @Scheduled(cron = "0 0 3 * * ?")
    public void recalculateDaily() {
        int processed = 0;
        int skipped = 0;
        int failed = 0;
        for (Staff staff : staffRepository.findAll()) {
            if (isFrozen(staff.getUserId())) {
                skipped++;
                continue;
            }
            try {
                staffScoreService.recalculate(staff.getUserId(), DAILY_REASON);
                processed++;
            } catch (RuntimeException ex) {
                failed++;
                log.warn("[StaffRankingScheduler] 服务人员 {} 重算失败：{}", staff.getUserId(), ex.getMessage());
            }
        }
        log.info("[StaffRankingScheduler] 每日重算结束：成功 {}，跳过冻结 {}，失败 {}",
                processed, skipped, failed);
    }

    private boolean isFrozen(Long userId) {
        return scoreRepository.findByUserId(userId)
                .map(StaffScore::getFrozen)
                .orElse(false);
    }
}
