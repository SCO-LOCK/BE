package com.scolock.BE_SCOLOCK.global.security.oauth2.handler;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

@Component
final class OAuth2Redirects {

    private final URI origin;

    OAuth2Redirects(@Value("${app.frontend.base-url}") URI origin) {
        if (!("https".equalsIgnoreCase(origin.getScheme()) || "http".equalsIgnoreCase(origin.getScheme()))
                || origin.getHost() == null || origin.getUserInfo() != null
                || origin.getQuery() != null || origin.getFragment() != null
                || !("".equals(origin.getPath()) || "/".equals(origin.getPath()))) {
            throw new IllegalArgumentException("app.frontend.base-url에는 경로 없이 프론트엔드 주소 하나를 지정하세요.");
        }
        this.origin = origin;
    }

    void toAgreements(HttpServletResponse response) throws IOException {
        redirect(response, "/signup/agreements");
    }

    void toCallback(HttpServletResponse response) throws IOException {
        redirect(response, "/auth/callback");
    }

    void toLoginError(HttpServletResponse response) throws IOException {
        redirect(response, "/login/error");
    }

    private void redirect(HttpServletResponse response, String path) throws IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.sendRedirect(origin.resolve(path).toASCIIString());
    }
}
