package com.scolock.BE_SCOLOCK.global.security.exception;

import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class SecurityExceptionHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper jsonMapper;

    // 401 인증 실패
    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {

        String challenge =
                authException instanceof InvalidBearerTokenException
                        ? "Bearer error=\"invalid_token\""
                        : "Bearer";

        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        writeErrorResponse(response, ErrorStatus.UNAUTHORIZED);
    }

    // 403 인가 실패
    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {

        writeErrorResponse(response, ErrorStatus.FORBIDDEN);
    }

    // OAuth2 인증 실패
    public void unauthorized(HttpServletResponse response) throws IOException {
        writeErrorResponse(response, ErrorStatus.UNAUTHORIZED);
    }

    // 공통 에러 응답 작성
    private void writeErrorResponse(
            HttpServletResponse response,
            ErrorStatus errorStatus
    ) throws IOException {

        response.setStatus(errorStatus.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");

        ApiResponse<Void> body = ApiResponse.onFailure(
                errorStatus.getCode(),
                errorStatus.getMessage(),
                null
        );

        jsonMapper.writeValue(response.getOutputStream(), body);

    }
}