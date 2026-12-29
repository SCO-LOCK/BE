package com.scolock.BE_SCOLOCK.global.security.token;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenCookieProvider {

    public static final String COOKIE_NAME = "refreshToken";
    private static final String COOKIE_PATH = "/auth";

    private final Clock clock;
    private final boolean secure;
    private final String sameSite;

    public RefreshTokenCookieProvider(
            Clock clock,
            @Value("${app.refresh-cookie.secure}") boolean secure,
            @Value("${app.refresh-cookie.same-site}") String sameSite
    ) {
        this.clock = clock;
        this.secure = secure;
        this.sameSite = sameSite;
    }

    // Refresh Token 쿠키 생성
    public ResponseCookie createCookie(String refreshToken, Instant expiresAt
    ) {
        Duration maxAge = Duration.between(clock.instant(), expiresAt);

        if (maxAge.isNegative() || maxAge.isZero()) {
            return deleteCookie();
        }

        return buildCookie(refreshToken, maxAge);
    }

    // RT 쿠키 삭제
    public ResponseCookie deleteCookie() {
        return buildCookie("", Duration.ZERO);
    }

    // 쿠키 공통 설정
    private ResponseCookie buildCookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}