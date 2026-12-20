package com.homeservice.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionReadinessValidatorTest {

    private static final String JWT = "a-very-long-production-jwt-secret-1234567890";
    private static final String CALLBACK = "a-very-long-payment-callback-secret-1234567890";
    private static final String ID_CARD_KEY = "a-very-long-id-card-encryption-key-1234567890";

    @Test
    void productionMustFailClosedWithoutRealProviders() {
        ProductionReadinessValidator validator = validator(ID_CARD_KEY, true, "https://example.com",
                "live", "live", "manual", List.of(), List.of());

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("真实支付适配器");
    }

    @Test
    void productionRejectsWeakIdCardKey() {
        ProductionReadinessValidator validator = validator("dev-only-change-me", true, "https://example.com",
                "live", "live", "manual", List.of(), List.of());

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ID_CARD_ENCRYPTION_KEY");
    }

    @Test
    void productionRequiresTlsTermination() {
        ProductionReadinessValidator validator = validator(ID_CARD_KEY, false, "https://example.com",
                "live", "live", "manual", List.of(), List.of());

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TLS_TERMINATED");
    }

    @Test
    void productionRequiresHttpsPublicBaseUrl() {
        ProductionReadinessValidator validator = validator(ID_CARD_KEY, true, "http://example.com",
                "live", "live", "manual", List.of(), List.of());

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_PUBLIC_BASE_URL");
    }

    @Test
    void productionPassesSecurityChecksBeforeProviderValidation() {
        ProductionReadinessValidator validator = validator(ID_CARD_KEY, true, "https://example.com",
                "live", "live", "manual", List.of(), List.of());

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("真实支付适配器")
                .hasMessageNotContaining("TLS_TERMINATED")
                .hasMessageNotContaining("APP_PUBLIC_BASE_URL");
    }

    private ProductionReadinessValidator validator(String idCardKey, boolean tlsTerminated, String publicBaseUrl,
                                                   String paymentMode, String smsMode, String identityMode,
                                                   List<com.homeservice.payment.PaymentGateway> gateways,
                                                   List<com.homeservice.messaging.PhoneCodeSender> senders) {
        return new ProductionReadinessValidator(JWT, CALLBACK, idCardKey, tlsTerminated, publicBaseUrl,
                paymentMode, smsMode, identityMode, gateways, senders);
    }
}
