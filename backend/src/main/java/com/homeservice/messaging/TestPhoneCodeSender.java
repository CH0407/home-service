package com.homeservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** dev/test 手机号验证码测试提供方，不发送真实短信。 */
@Component
@Profile({"dev", "test"})
public class TestPhoneCodeSender implements PhoneCodeSender {

    private static final Logger log = LoggerFactory.getLogger(TestPhoneCodeSender.class);

    @Override
    public void send(String phone, String code) {
        log.info("[TestSMS] 手机号 {} 的测试验证码已生成（仅 dev/test）", mask(phone));
    }

    @Override
    public boolean exposesTestCode() {
        return true;
    }

    private String mask(String phone) {
        return phone.length() < 7 ? "****" : phone.substring(0, 3) + "****" + phone.substring(7);
    }
}
