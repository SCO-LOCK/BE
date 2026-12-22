package com.scolock.BE_SCOLOCK.global.config.guest;

import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class GuestOriginInterceptor implements HandlerInterceptor {

    private static final Set<String> SAFE_METHODS =
            Set.of("GET", "HEAD", "OPTIONS");
    private final Set<String> allowedOrigins;

    public GuestOriginInterceptor(@Value("${app.guest.allowed-origins}") String[] allowedOrigins) {
        this.allowedOrigins = Set.of(allowedOrigins);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (SAFE_METHODS.contains(request.getMethod())) {
            return true;
        }
        String origin = request.getHeader("Origin");
        if (origin == null || !allowedOrigins.contains(origin)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
        return true;
    }
}
