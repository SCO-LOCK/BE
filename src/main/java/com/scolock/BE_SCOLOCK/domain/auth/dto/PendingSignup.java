package com.scolock.BE_SCOLOCK.domain.auth.dto;

import java.io.Serializable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

public record PendingSignup(
        SocialUserInfo socialUserInfo,
        Instant createdAt,
        String termsVersion,
        String privacyVersion
) implements Serializable {
    private static final Duration EXPIRATION = Duration.ofMinutes(10);

    public static PendingSignup create(
            SocialUserInfo socialUserInfo, String termsVersion, String privacyVersion, Clock clock
    ) {
        return new PendingSignup(socialUserInfo, clock.instant(), termsVersion, privacyVersion);
    }

    public boolean isExpired(Clock clock) {
        return !clock.instant().isBefore(createdAt.plus(EXPIRATION));
    }
}
