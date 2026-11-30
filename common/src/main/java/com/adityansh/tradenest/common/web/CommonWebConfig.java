package com.adityansh.tradenest.common.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Import this from every service: JSON error handling + the shared JWT service. */
@Configuration
@Import(GlobalExceptionHandler.class)
public class CommonWebConfig {

    @Bean
    public JwtService jwtService(@Value("${tradenest.jwt.secret}") String secret,
                                 @Value("${tradenest.jwt.expiry-minutes:120}") long expiryMinutes) {
        if (secret.startsWith("dev-only")) {
            org.slf4j.LoggerFactory.getLogger(CommonWebConfig.class)
                    .warn("Using the built-in DEV JWT secret. Set JWT_SECRET before deploying anywhere public.");
        }
        return new JwtService(secret, expiryMinutes);
    }
}
