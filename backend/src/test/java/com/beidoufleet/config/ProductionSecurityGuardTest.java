package com.beidoufleet.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecurityGuardTest {

    private static final String STRONG_SECRET = "a-production-secret-with-more-than-thirty-two-bytes";

    @Test
    void rejectsDemoSecretWhenProdProfileIsActive() {
        MockEnvironment environment = new MockEnvironment().withProperty("unused", "value");
        environment.setActiveProfiles("prod");

        ProductionSecurityGuard guard = new ProductionSecurityGuard(environment, ProductionSecurityGuard.DEMO_SECRET);

        assertThatThrownBy(guard::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void rejectsShortSecretWhenProdProfileIsActive() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");

        ProductionSecurityGuard guard = new ProductionSecurityGuard(environment, "too-short");

        assertThatThrownBy(guard::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void acceptsStrongSecretInProduction() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");

        ProductionSecurityGuard guard = new ProductionSecurityGuard(environment, STRONG_SECRET);

        assertThatCode(guard::afterPropertiesSet).doesNotThrowAnyException();
    }

    @Test
    void allowsDemoSecretDuringLocalDevelopment() {
        MockEnvironment environment = new MockEnvironment();

        ProductionSecurityGuard guard = new ProductionSecurityGuard(environment, ProductionSecurityGuard.DEMO_SECRET);

        assertThatCode(guard::afterPropertiesSet).doesNotThrowAnyException();
    }
}
