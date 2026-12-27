package com.scolock.BE_SCOLOCK.domain.auth.service;

import com.scolock.BE_SCOLOCK.domain.auth.dto.IssuedSession;
import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenPair;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.security.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class TokenService {

    private final JwtTokenProvider jwtTokenProvider;
    private final AuthSessionService authSessionService;

    // 로그인 및 회원가입 완료 시 토큰 발급
    public TokenPair issueTokens(User user) {
        IssuedSession session = authSessionService.createSession(user);
        return createTokenPair(session);
    }

    // AT 및 RT 재발급
    public TokenPair reissueTokens(String refreshToken) {
        IssuedSession session = authSessionService.rotateRefreshToken(refreshToken);
        return createTokenPair(session);
    }

    // 토큰 발급 결과 생성
    private TokenPair createTokenPair(IssuedSession session) {
        String accessToken = jwtTokenProvider.createAccessToken(
                session.userId(),
                session.sessionId()
        );
        return new TokenPair(accessToken, session.refreshToken(), session.expiresAt());
    }
}