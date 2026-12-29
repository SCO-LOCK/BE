package com.scolock.BE_SCOLOCK.global.security.oauth2.handler;

import com.scolock.BE_SCOLOCK.domain.auth.dto.IssuedSession;
import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthService;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthSessionService;
import com.scolock.BE_SCOLOCK.domain.auth.service.SignupSessionService;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import com.scolock.BE_SCOLOCK.global.security.oauth2.mapper.GoogleUserInfoMapper;
import com.scolock.BE_SCOLOCK.global.security.token.RefreshTokenCookieProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final SignupSessionService signupSessionService;
    private final AuthSessionService authSessionService;
    private final RefreshTokenCookieProvider refreshTokenCookieProvider;
    private final OAuth2Redirects redirects;
    private final OAuth2FailureHandler failureHandler;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        signupSessionService.clear(request);

        if (!(authentication instanceof OAuth2AuthenticationToken token)
                || !"google".equals(token.getAuthorizedClientRegistrationId())
                || !(token.getPrincipal() instanceof OidcUser google)) {
            failureHandler.reject(request, response);
            return;
        }

        SocialUserInfo info = GoogleUserInfoMapper.from(google);
        try {
            Optional<User> member = authService.login(info);
            if (member.isEmpty()) {
                // 약관 동의 POST까지 Google 인증과 가입 대기 정보를 같은 세션에 유지한다.
                signupSessionService.save(request, info);
                redirects.toAgreements(response);
                return;
            }

            // 프론트엔드 콜백에서 /auth/refresh를 호출할 때 액세스 토큰을 발급한다.
            IssuedSession session = authSessionService.createSession(member.get());
            ResponseCookie cookie = refreshTokenCookieProvider.createCookie(
                    session.refreshToken(), session.expiresAt());
            signupSessionService.invalidate(request);
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
            redirects.toCallback(response);
        } catch (GeneralException exception) {
            failureHandler.reject(request, response);
        }
    }
}
