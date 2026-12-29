package com.scolock.BE_SCOLOCK.domain.auth.service;

import com.scolock.BE_SCOLOCK.domain.auth.dto.IssuedSession;
import com.scolock.BE_SCOLOCK.domain.auth.entity.AuthSession;
import com.scolock.BE_SCOLOCK.domain.auth.repository.AuthSessionRepository;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import com.scolock.BE_SCOLOCK.global.security.jwt.JwtProperties;
import com.scolock.BE_SCOLOCK.global.security.token.RefreshTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthSessionService {

    private static final Pattern REFRESH_TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final AuthSessionRepository authSessionRepository;
    private final RefreshTokenProvider refreshTokenProvider;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    // 로그인 세션 생성
    @Transactional
    public IssuedSession createSession(User user) {
        if (user.getId() == null || !user.isVerified()) {
            throw new GeneralException(ErrorStatus.UNAUTHORIZED);
        }

        Instant now = clock.instant();

        String refreshToken = refreshTokenProvider.createRefreshToken();
        String tokenHash = refreshTokenProvider.hashRefreshToken(refreshToken);

        AuthSession session = AuthSession.builder()
                .user(user)
                .refreshTokenHash(tokenHash)
                .expiresAt(now.plus(jwtProperties.refreshTokenExpiration()))
                .build();

        AuthSession savedSession = authSessionRepository.save(session);

        return new IssuedSession(
                user.getId(),
                savedSession.getId(),
                refreshToken,
                savedSession.getExpiresAt()
        );
    }

    // 로그인 세션 유효성 검증
    public boolean isSessionActive(Long userId, UUID sessionId) {
        Instant now = clock.instant();

        return authSessionRepository.findByIdAndUserId(sessionId, userId)
                .filter(session -> session.isActive(now))
                .filter(session -> session.getUser().isVerified())
                .isPresent();
    }

    // Refresh Token 재발급
    @Transactional
    public IssuedSession rotateRefreshToken(String refreshToken) {
        Instant now = clock.instant();

        AuthSession session = findSessionByRefreshToken(refreshToken);

        if (!session.isActive(now) || !session.getUser().isVerified()) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }

        String newRefreshToken = refreshTokenProvider.createRefreshToken();
        String newTokenHash = refreshTokenProvider.hashRefreshToken(newRefreshToken);

        session.rotateRefreshToken(newTokenHash, now);

        return new IssuedSession(
                session.getUser().getId(),
                session.getId(),
                newRefreshToken,
                session.getExpiresAt()
        );
    }

    // 현재 기기 로그아웃
    @Transactional
    public void revokeSession(String refreshToken) {
        AuthSession session = findSessionByRefreshToken(refreshToken);
        session.revoke(clock.instant());
    }

    // 전체 기기 로그아웃
    @Transactional
    public void revokeAllSessions(Long userId) {
        Instant now = clock.instant();
        authSessionRepository.findAllByUserIdAndRevokedAtIsNull(userId)
                .forEach(session -> session.revoke(now));
    }

    // RT 형식 검증 및 로그인 세션 조회
    private AuthSession findSessionByRefreshToken(String refreshToken) {
        if (refreshToken == null || !REFRESH_TOKEN_PATTERN.matcher(refreshToken).matches()) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }

        String tokenHash = refreshTokenProvider.hashRefreshToken(refreshToken);

        return authSessionRepository.findByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN));
    }
}