package com.scolock.BE_SCOLOCK.global.security.jwt;

import com.scolock.BE_SCOLOCK.domain.auth.service.AuthSessionService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtSessionValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error INVALID_SESSION =
            new OAuth2Error("invalid_token", "유효하지 않은 로그인 세션입니다.", null);

    private final AuthSessionService authSessionService;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Object subject = jwt.getClaims().get("sub");
        Object sid = jwt.getClaims().get("sid");

        if (!(subject instanceof String userIdValue) || !(sid instanceof String sessionIdValue)) {
            return invalidSession();
        }

        Long userId;
        UUID sessionId;

        try {
            userId = Long.parseLong(userIdValue);
            sessionId = UUID.fromString(sessionIdValue);
        } catch (IllegalArgumentException e) {
            return invalidSession();
        }

        if (userId <= 0
                || !sessionId.toString().equalsIgnoreCase(sessionIdValue)) {
            return invalidSession();
        }

        if (!authSessionService.isSessionActive(userId, sessionId)) {
            return invalidSession();
        }

        return OAuth2TokenValidatorResult.success();
    }

    private OAuth2TokenValidatorResult invalidSession() {
        return OAuth2TokenValidatorResult.failure(INVALID_SESSION);
    }
}