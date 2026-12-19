package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.PhoneCodeRequest;
import com.homeservice.dto.response.PhoneCodeResponse;
import com.homeservice.entity.PhoneVerificationCode;
import com.homeservice.messaging.PhoneCodeSender;
import com.homeservice.repository.PhoneVerificationCodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

/** 手机号验证码：开发/测试使用明确标识的测试发送方，生产环境由 fail-closed 校验阻止降级。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PhoneVerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int EXPIRE_MINUTES = 5;
    private static final int MAX_ATTEMPTS = 5;

    private final PhoneVerificationCodeRepository codeRepository;
    private final PasswordEncoder passwordEncoder;
    private final PhoneCodeSender phoneCodeSender;

    @Transactional(rollbackFor = Exception.class)
    public PhoneCodeResponse send(PhoneCodeRequest request) {
        String phone = request.phone().trim();
        LocalDateTime now = LocalDateTime.now();
        codeRepository.findFirstByPhoneAndPurposeOrderByCreatedAtDesc(phone, request.purpose())
                .ifPresent(latest -> {
                    if (latest.getCreatedAt() != null && latest.getCreatedAt().plusSeconds(60).isAfter(now)) {
                        throw new BizException(40111, "验证码发送过于频繁，请 60 秒后重试", HttpStatus.TOO_MANY_REQUESTS);
                    }
                });
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        PhoneVerificationCode record = new PhoneVerificationCode();
        record.setPhone(phone);
        record.setPurpose(request.purpose());
        record.setCodeHash(passwordEncoder.encode(code));
        record.setExpiresAt(now.plusMinutes(EXPIRE_MINUTES));
        record.setAttempts(0);
        codeRepository.save(record);
        phoneCodeSender.send(phone, code);
        boolean testMode = phoneCodeSender.exposesTestCode();
        return new PhoneCodeResponse(EXPIRE_MINUTES * 60, testMode ? code : null, testMode);
    }

    @Transactional(noRollbackFor = BizException.class)
    public void verifyAndConsume(String phone, String purpose, String code) {
        PhoneVerificationCode record = codeRepository
                .findFirstByPhoneAndPurposeAndUsedAtIsNullOrderByCreatedAtDesc(phone, purpose)
                .orElseThrow(() -> new BizException(40110, "请先获取手机号验证码", HttpStatus.BAD_REQUEST));
        LocalDateTime now = LocalDateTime.now();
        if (record.getExpiresAt().isBefore(now)) {
            throw new BizException(40110, "手机号验证码已过期，请重新获取", HttpStatus.BAD_REQUEST);
        }
        if (record.getAttempts() >= MAX_ATTEMPTS) {
            throw new BizException(40110, "验证码错误次数过多，请重新获取", HttpStatus.BAD_REQUEST);
        }
        if (!passwordEncoder.matches(code, record.getCodeHash())) {
            record.setAttempts(record.getAttempts() + 1);
            codeRepository.save(record);
            throw new BizException(40110, "手机号验证码不正确", HttpStatus.BAD_REQUEST);
        }
        record.setUsedAt(now);
        codeRepository.save(record);
    }
}
