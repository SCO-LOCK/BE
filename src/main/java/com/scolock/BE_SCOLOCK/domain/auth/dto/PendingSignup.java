package com.scolock.BE_SCOLOCK.domain.auth.dto;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;

public record PendingSignup(SocialUserInfo socialUserInfo, Instant createdAt) implements Serializable {
    private static final Duration EXPIRATION = Duration.ofMinutes(10);

    public static PendingSignup create(SocialUserInfo socialUserInfo) {
        return new PendingSignup(socialUserInfo, Instant.now());
    }

    public boolean isExpired() {
        return !Instant.now().isBefore(createdAt.plus(EXPIRATION));
    }
}