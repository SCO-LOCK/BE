package com.scolock.BE_SCOLOCK.global.security.oauth2.handler;

import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenPair;
import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenResponse;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthService;
import com.scolock.BE_SCOLOCK.domain.auth.service.SignupSessionService;
import com.scolock.BE_SCOLOCK.domain.auth.service.TokenService;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import com.scolock.BE_SCOLOCK.global.security.oauth2.mapper.GoogleUserInfoMapper;
import com.scolock.BE_SCOLOCK.global.security.token.RefreshTokenCookieProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final SignupSessionService signupSessionService;
    private final TokenService tokenService;
    private final RefreshTokenCookieProvider refreshTokenCookieProvider;
    private final JsonMapper jsonMapper;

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
            reject(request, response, HttpServletResponse.SC_UNAUTHORIZED, "지원하지 않는 로그인입니다.");
            return;
        }

        SocialUserInfo info = GoogleUserInfoMapper.from(google);

        try {
            Optional<User> member = authService.login(info);
            // 신규 회원 또는 약관 동의 미완료 회원
            if (member.isEmpty()) {
                signupSessionService.save(request, info);
                response.sendRedirect(
                        request.getContextPath() + "/auth/agreements"
                );
                return;
            }

            // 기존 회원 로그인
            TokenPair tokenPair = tokenService.issueTokens(member.get());
            signupSessionService.invalidate(request);
            writeTokenResponse(response, tokenPair);

        } catch (GeneralException exception) {
            var error = exception.getErrorReasonHttpStatus();
            reject(request, response, error.getHttpStatus().value(), error.getMessage());
        }
    }

    private void writeTokenResponse(
            HttpServletResponse response,
            TokenPair tokenPair
    ) throws IOException {
        ResponseCookie refreshCookie =
                refreshTokenCookieProvider.createCookie(
                        tokenPair.refreshToken(),
                        tokenPair.refreshTokenExpiresAt()
                );
        response.addHeader(
                HttpHeaders.SET_COOKIE,
                refreshCookie.toString()
        );

        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        jsonMapper.writeValue(
                response.getOutputStream(),
                ApiResponse.onSuccess(TokenResponse.from(tokenPair))
        );
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, int status, String message)
            throws IOException {
        SecurityContextHolder.clearContext();
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.setStatus(status);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write(message);
    }
}
