package com.homeservice.config;

import com.homeservice.entity.StaffApplication;
import com.homeservice.repository.StaffApplicationRepository;
import com.homeservice.security.IdCardCrypto;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 启动时将存量明文身份证号加密存储，重复执行幂等。 */
@Component
@Profile("!standalone")
@RequiredArgsConstructor
public class IdCardEncryptionMigrator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IdCardEncryptionMigrator.class);

    private final StaffApplicationRepository applicationRepository;
    private final IdCardCrypto idCardCrypto;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<StaffApplication> legacy = applicationRepository.findByIdCardIsNotNull().stream()
                .filter(application -> !idCardCrypto.isEncrypted(application.getIdCard()))
                .toList();
        if (legacy.isEmpty()) {
            return;
        }
        for (StaffApplication application : legacy) {
            application.setIdCard(idCardCrypto.encrypt(application.getIdCard()));
        }
        applicationRepository.saveAll(legacy);
        log.info("已将 {} 条历史入驻申请身份证号加密存储", legacy.size());
    }
}
