package com.homeservice;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.PhoneCodeRequest;
import com.homeservice.service.PhoneVerificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PhoneVerificationServiceTest {

    @Autowired
    private PhoneVerificationService service;

    @Test
    @DisplayName("测试短信明确返回测试验证码，验证码只能消费一次")
    void testCodeShouldBeExplicitAndSingleUse() {
        String phone = "139" + String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));
        var response = service.send(new PhoneCodeRequest(phone, "REGISTER"));

        assertThat(response.testMode()).isTrue();
        assertThat(response.devCode()).matches("\\d{6}");
        service.verifyAndConsume(phone, "REGISTER", response.devCode());

        assertThatThrownBy(() -> service.verifyAndConsume(phone, "REGISTER", response.devCode()))
                .isInstanceOf(BizException.class)
                .extracting(error -> ((BizException) error).getCode())
                .isEqualTo(40110);
    }
}
