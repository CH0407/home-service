package com.homeservice.config;

import com.homeservice.service.StaffQualificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class CredentialExpiryScheduler {

    private final StaffQualificationService qualificationService;

    @Scheduled(cron = "0 10 1 * * ?")
    public void suspendExpiredStaff() {
        qualificationService.suspendExpiredStaff();
    }
}
