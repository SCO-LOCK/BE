package com.scolock.BE_SCOLOCK.domain.auth.controller;

import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenPair;
import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenResponse;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthSessionService;
import com.scolock.BE_SCOLOCK.domain.auth.service.TokenService;
import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.security.token.RefreshTokenCookieProvider;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    private final TokenService tokenService;
    private final AuthSessionService authSessionService;
    private final RefreshTokenCookieProvider refreshTokenCookieProvider;

    // 토큰 재발급
    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(
            @CookieValue(name = RefreshTokenCookieProvider.COOKIE_NAME,required = false)
            String refreshToken,HttpServletResponse response
    ) {
        TokenPair tokenPair =tokenService.reissueTokens(refreshToken);

        ResponseCookie refreshCookie =
                refreshTokenCookieProvider.createCookie(
                        tokenPair.refreshToken(),
                        tokenPair.refreshTokenExpiresAt()
                );

        response.addHeader( HttpHeaders.SET_COOKIE,refreshCookie.toString());

        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");

        return ApiResponse.onSuccess(TokenResponse.from(tokenPair));
    }

    // 현재 기기 로그아웃
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @CookieValue(name = RefreshTokenCookieProvider.COOKIE_NAME, required = false)
            String refreshToken, HttpServletResponse response)
    {
        authSessionService.revokeSession(refreshToken);

        ResponseCookie deleteCookie = refreshTokenCookieProvider.deleteCookie();

        response.addHeader(HttpHeaders.SET_COOKIE, deleteCookie.toString());

        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");

        return ApiResponse.onSuccess(null);
    }

    // 로그인 세션 동시 변경 충돌 처리
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handleSessionConflict(
            OptimisticLockingFailureException exception
    ) {
        ErrorStatus error = ErrorStatus.AUTH_SESSION_CONFLICT;

        return ResponseEntity.status(error.getHttpStatus())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(ApiResponse.onFailure(
                        error.getCode(),
                        error.getMessage(),
                        null
                ));
    }
}