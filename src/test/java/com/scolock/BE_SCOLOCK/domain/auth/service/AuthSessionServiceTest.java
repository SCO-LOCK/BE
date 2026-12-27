package com.scolock.BE_SCOLOCK.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.scolock.BE_SCOLOCK.domain.auth.entity.AuthSession;
import com.scolock.BE_SCOLOCK.domain.auth.repository.AuthSessionRepository;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import com.scolock.BE_SCOLOCK.global.security.jwt.JwtProperties;
import com.scolock.BE_SCOLOCK.global.security.token.RefreshTokenProvider;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthSessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");
    private static final Instant EXPIRES_AT = NOW.plus(Duration.ofHours(1));

    @Mock AuthSessionRepository repository;

    private final RefreshTokenProvider tokens = new RefreshTokenProvider();
    private final String refreshToken = tokens.createRefreshToken();
    private AuthSessionService service;
    private User user;

    @BeforeEach
    void setUp() {
        var properties = new JwtProperties("scolock", "scolock-api", Duration.ofMinutes(30), Duration.ofDays(14));
        service = new AuthSessionService(repository, tokens, properties, Clock.fixed(NOW, ZoneOffset.UTC));
        user = User.builder().provider(SocialProvider.GOOGLE).providerId("google-sub").build();
        ReflectionTestUtils.setField(user, "id", 42L);
    }

    @Test
    void rotationReplacesOnlyTheTokenAndRejectsThePreviousOne() {
        user.completeAgreement();
        AuthSession session = session(refreshToken, EXPIRES_AT);
        lookupByCurrentHash(session);

        var issued = service.rotateRefreshToken(refreshToken);

        assertThat(issued.userId()).isEqualTo(user.getId());
        assertThat(issued.sessionId()).isEqualTo(session.getId());
        assertThat(issued.expiresAt()).isEqualTo(EXPIRES_AT);
        assertThat(session.getExpiresAt()).isEqualTo(EXPIRES_AT);
        assertThat(issued.refreshToken()).isNotEqualTo(refreshToken);
        assertThat(session.getRefreshTokenHash()).isEqualTo(tokens.hashRefreshToken(issued.refreshToken()));

        assertInvalidToken(() -> service.rotateRefreshToken(refreshToken));
        service.revokeSession(issued.refreshToken());
        assertThat(session.isRevoked()).isTrue();
    }

    @Test
    void logoutRevokesOnlyTheCurrentDeviceAndPreventsRefresh() {
        user.completeAgreement();
        AuthSession current = session(refreshToken, EXPIRES_AT);
        String otherToken = tokens.createRefreshToken();
        AuthSession other = session(otherToken, EXPIRES_AT);
        lookupByCurrentHash(current, other);

        service.revokeSession(refreshToken);

        assertThat(current.getRevokedAt()).isEqualTo(NOW);
        assertInvalidToken(() -> service.rotateRefreshToken(refreshToken));
        assertThat(service.rotateRefreshToken(otherToken).sessionId()).isEqualTo(other.getId());
    }

    @Test
    void repeatedLogoutPreservesTheOriginalRevocationTime() {
        AuthSession session = session(refreshToken, EXPIRES_AT);
        Instant revokedAt = NOW.minusSeconds(60);
        session.revoke(revokedAt);
        lookupByCurrentHash(session);

        service.revokeSession(refreshToken);

        assertThat(session.getRevokedAt()).isEqualTo(revokedAt);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsRefreshAtOrAfterExpiry(long secondsFromNow) {
        user.completeAgreement();
        AuthSession session = session(refreshToken, NOW.plusSeconds(secondsFromNow));
        lookupByCurrentHash(session);

        assertInvalidToken(() -> service.rotateRefreshToken(refreshToken));
        assertThat(session.getRefreshTokenHash()).isEqualTo(tokens.hashRefreshToken(refreshToken));
    }

    @Test
    void rejectsRefreshWithoutRequiredAgreements() {
        AuthSession session = session(refreshToken, EXPIRES_AT);
        lookupByCurrentHash(session);

        assertInvalidToken(() -> service.rotateRefreshToken(refreshToken));
        assertThat(session.getRefreshTokenHash()).isEqualTo(tokens.hashRefreshToken(refreshToken));
    }

    @Test
    void rejectsUnknownTokenForRefreshAndLogout() {
        AuthSession session = session(tokens.createRefreshToken(), EXPIRES_AT);
        lookupByCurrentHash(session);

        assertInvalidToken(() -> service.rotateRefreshToken(refreshToken));
        assertInvalidToken(() -> service.revokeSession(refreshToken));
        assertThat(session.isRevoked()).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"invalid-token", "012345678901234567890123456789012345678901!"})
    void rejectsMissingOrMalformedTokensBeforeLookup(String value) {
        assertInvalidToken(() -> service.rotateRefreshToken(value));
        assertInvalidToken(() -> service.revokeSession(value));

        verifyNoInteractions(repository);
    }

    private AuthSession session(String token, Instant expiresAt) {
        AuthSession session = AuthSession.builder()
                .user(user)
                .refreshTokenHash(tokens.hashRefreshToken(token))
                .expiresAt(expiresAt)
                .build();
        ReflectionTestUtils.setField(session, "id", UUID.randomUUID());
        return session;
    }

    private void lookupByCurrentHash(AuthSession... sessions) {
        // 재발급 후에는 변경된 해시로만 세션을 찾을 수 있다.
        when(repository.findByRefreshTokenHash(anyString())).thenAnswer(invocation -> {
            String hash = invocation.getArgument(0);
            return Arrays.stream(sessions)
                    .filter(session -> session.getRefreshTokenHash().equals(hash))
                    .findFirst();
        });
    }

    private void assertInvalidToken(ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(GeneralException.class,
                exception -> assertThat(exception.getCode()).isEqualTo(ErrorStatus.INVALID_REFRESH_TOKEN));
    }
}
