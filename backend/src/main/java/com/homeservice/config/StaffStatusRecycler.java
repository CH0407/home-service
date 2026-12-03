package com.homeservice.config;

import com.homeservice.service.StaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 服务人员状态回流：已成交且无在途订单时回到空闲（EX-10）。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class StaffStatusRecycler {

    private final StaffService staffService;

    @Scheduled(fixedRate = 600_000)
    public void recycleServedStaff() {
        staffService.recycleServedStaff();
    }
}
