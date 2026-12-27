package com.scolock.BE_SCOLOCK.global.security.jwt;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String issuer,
        String audience,
        Duration accessTokenExpiration,
        Duration refreshTokenExpiration
) {
}