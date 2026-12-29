package com.scolock.BE_SCOLOCK.domain.auth.dto;

public record TokenResponse(
        String accessToken,
        String tokenType
) {
    public static TokenResponse from(TokenPair tokenPair) {
        return new TokenResponse(tokenPair.accessToken(), "Bearer");
    }

    @Override
    public String toString() {
        return "TokenResponse[REDACTED]";
    }
}