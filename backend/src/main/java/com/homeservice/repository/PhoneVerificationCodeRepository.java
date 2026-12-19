package com.homeservice.repository;

import com.homeservice.entity.PhoneVerificationCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface PhoneVerificationCodeRepository extends JpaRepository<PhoneVerificationCode, Long> {

    Optional<PhoneVerificationCode> findFirstByPhoneAndPurposeOrderByCreatedAtDesc(String phone, String purpose);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PhoneVerificationCode> findFirstByPhoneAndPurposeAndUsedAtIsNullOrderByCreatedAtDesc(
            String phone, String purpose);
}
