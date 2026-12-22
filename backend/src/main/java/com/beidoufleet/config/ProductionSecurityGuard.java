package com.beidoufleet.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Prevents a production deployment from accidentally starting with the
 * repository's demo JWT secret.
 */
@Component
public class ProductionSecurityGuard implements InitializingBean {

    static final String DEMO_SECRET = "beidou-fleet-demo-secret-key-change-in-production-2026";

    private final Environment environment;
    private final String jwtSecret;

    public ProductionSecurityGuard(
            Environment environment,
            @Value("${app.security.jwt.secret}") String jwtSecret
    ) {
        this.environment = environment;
        this.jwtSecret = jwtSecret;
    }

    @Override
    public void afterPropertiesSet() {
        boolean production = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> profile.equalsIgnoreCase("prod"));
        if (!production) {
            return;
        }
        if (jwtSecret == null
                || jwtSecret.isBlank()
                || DEMO_SECRET.equals(jwtSecret)
                || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "生产环境必须通过 JWT_SECRET 配置至少 32 字节的随机密钥，不能使用仓库中的演示密钥");
        }
    }
}
