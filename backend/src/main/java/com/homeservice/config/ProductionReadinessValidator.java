package com.homeservice.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import com.homeservice.payment.PaymentGateway;
import com.homeservice.messaging.PhoneCodeSender;

import java.util.List;

/**
 * 生产环境 fail-closed 校验：测试支付、测试短信和开发密钥不得进入生产。
 * 真实支付/短信适配器尚未配置时，应用应停止启动，而不是静默降级。
 */
@Component
@Profile("prod")
public class ProductionReadinessValidator {

    private final String jwtSecret;
    private final String paymentCallbackSecret;
    private final String idCardEncryptionKey;
    private final boolean tlsTerminated;
    private final String publicBaseUrl;
    private final String paymentMode;
    private final String smsMode;
    private final String identityMode;
    private final List<PaymentGateway> paymentGateways;
    private final List<PhoneCodeSender> phoneCodeSenders;

    public ProductionReadinessValidator(
            @Value("${app.jwt.secret:}") String jwtSecret,
            @Value("${app.payment.callback-secret:}") String paymentCallbackSecret,
            @Value("${app.crypto.id-card-key:}") String idCardEncryptionKey,
            @Value("${app.security.tls-terminated:false}") boolean tlsTerminated,
            @Value("${app.security.public-base-url:}") String publicBaseUrl,
            @Value("${app.providers.payment-mode:disabled}") String paymentMode,
            @Value("${app.providers.sms-mode:disabled}") String smsMode,
            @Value("${app.providers.identity-mode:manual}") String identityMode,
            List<PaymentGateway> paymentGateways,
            List<PhoneCodeSender> phoneCodeSenders) {
        this.jwtSecret = jwtSecret;
        this.paymentCallbackSecret = paymentCallbackSecret;
        this.idCardEncryptionKey = idCardEncryptionKey;
        this.tlsTerminated = tlsTerminated;
        this.publicBaseUrl = publicBaseUrl;
        this.paymentMode = paymentMode;
        this.smsMode = smsMode;
        this.identityMode = identityMode;
        this.paymentGateways = paymentGateways;
        this.phoneCodeSenders = phoneCodeSenders;
    }

    @PostConstruct
    public void validate() {
        requireSecret("JWT_SECRET", jwtSecret);
        requireSecret("PAYMENT_CALLBACK_SECRET", paymentCallbackSecret);
        requireSecret("ID_CARD_ENCRYPTION_KEY", idCardEncryptionKey);
        if (!tlsTerminated) {
            throw new IllegalStateException("生产环境必须通过 HTTPS 网关终结 TLS，并设置 TLS_TERMINATED=true");
        }
        if (publicBaseUrl == null || !publicBaseUrl.startsWith("https://")) {
            throw new IllegalStateException("生产环境 APP_PUBLIC_BASE_URL 必须为 https:// 开头的公网地址");
        }
        if (!"live".equalsIgnoreCase(paymentMode)) {
            throw new IllegalStateException("生产环境必须配置并启用真实支付适配器（PAYMENT_PROVIDER_MODE=live）");
        }
        if (paymentGateways.isEmpty()) {
            throw new IllegalStateException("生产环境没有可用的真实支付适配器；当前仅有 dev/test 模拟实现");
        }
        if (!"live".equalsIgnoreCase(smsMode)) {
            throw new IllegalStateException("生产环境必须配置并启用真实短信适配器（SMS_PROVIDER_MODE=live）");
        }
        if (phoneCodeSenders.isEmpty()) {
            throw new IllegalStateException("生产环境没有可用的真实短信提供方；当前仅有 dev/test 测试实现");
        }
        if (!"manual".equalsIgnoreCase(identityMode) && !"third-party".equalsIgnoreCase(identityMode)) {
            throw new IllegalStateException("生产环境实名模式只能是 manual 或 third-party");
        }
    }

    private void requireSecret(String name, String value) {
        if (value == null || value.isBlank() || value.length() < 32
                || value.contains("change-me") || value.contains("dev-only")) {
            throw new IllegalStateException(name + " 未配置为至少 32 字节的非示例密钥");
        }
    }
}
