package com.homeservice.dto.response;

/** 测试提供方会返回 devCode；真实短信提供方必须返回 null。 */
public record PhoneCodeResponse(int expiresInSeconds, String devCode, boolean testMode) {
}
