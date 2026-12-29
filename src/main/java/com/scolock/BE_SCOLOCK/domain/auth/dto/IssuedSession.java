package com.scolock.BE_SCOLOCK.domain.auth.dto;

import java.time.Instant;
import java.util.UUID;

public record IssuedSession(
        Long userId,
        UUID sessionId,
        String refreshToken,
        Instant expiresAt
) {
    @Override
    public String toString() {
        return "IssuedSession[REDACTED]";
    }
}