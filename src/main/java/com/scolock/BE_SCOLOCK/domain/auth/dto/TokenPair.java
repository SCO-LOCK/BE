package com.scolock.BE_SCOLOCK.domain.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

public record TokenPair(
        String accessToken,
        @JsonIgnore String refreshToken,
        Instant refreshTokenExpiresAt
) {
    @Override
    public String toString() {
        return "TokenPair[REDACTED]";
    }
}