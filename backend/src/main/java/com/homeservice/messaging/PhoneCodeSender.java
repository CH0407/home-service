package com.homeservice.messaging;

/** 短信提供方接口；真实提供方在拿到签名、模板和凭证后实现。 */
public interface PhoneCodeSender {

    void send(String phone, String code);

    /** 仅测试发送方允许把验证码作为明确标识的测试数据返回给本地页面。 */
    default boolean exposesTestCode() {
        return false;
    }
}
