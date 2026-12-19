package com.homeservice.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionReadinessValidatorTest {

    @Test
    void productionMustFailClosedWithoutRealProviders() {
        ProductionReadinessValidator validator = new ProductionReadinessValidator(
                "a-very-long-production-jwt-secret-1234567890",
                "a-very-long-payment-callback-secret-1234567890",
                "live", "live", "manual", List.of(), List.of());

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("真实支付适配器");
    }
}
