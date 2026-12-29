package com.scolock.BE_SCOLOCK.global.security.oauth2.handler;

import com.scolock.BE_SCOLOCK.domain.auth.service.SignupSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OAuth2FailureHandler implements AuthenticationFailureHandler {

    private final SignupSessionService signupSessionService;
    private final OAuth2Redirects redirects;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {
        reject(request, response);
    }

    void reject(HttpServletRequest request, HttpServletResponse response) throws IOException {
        signupSessionService.invalidate(request);
        redirects.toLoginError(response);
    }
}
