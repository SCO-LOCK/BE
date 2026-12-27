package com.scolock.BE_SCOLOCK.global.security.oauth2.handler;

import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthService;
import com.scolock.BE_SCOLOCK.domain.auth.service.SignupSessionService;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import com.scolock.BE_SCOLOCK.global.security.oauth2.mapper.GoogleUserInfoMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final SignupSessionService signupSessionService;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        signupSessionService.clear(request);
        if (!(authentication instanceof OAuth2AuthenticationToken token)
                || !"google".equals(token.getAuthorizedClientRegistrationId())
                || !(token.getPrincipal() instanceof OidcUser google)) {
            reject(request, response, HttpServletResponse.SC_UNAUTHORIZED, "지원하지 않는 로그인입니다.");
            return;
        }

        SocialUserInfo info = GoogleUserInfoMapper.from(google);
        try {
            if (authService.login(info).isEmpty()) {
                signupSessionService.save(request, info);
                response.sendRedirect(request.getContextPath() + "/auth/agreements");
                return;
            }
        } catch (GeneralException exception) {
            var error = exception.getErrorReasonHttpStatus();
            reject(request, response, error.getHttpStatus().value(), error.getMessage());
            return;
        }

        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write("구글 로그인 성공");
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
