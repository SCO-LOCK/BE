package com.scolock.BE_SCOLOCK.domain.agreement.controller;

import com.scolock.BE_SCOLOCK.domain.auth.dto.PendingSignup;
import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenPair;
import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenResponse;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthService;
import com.scolock.BE_SCOLOCK.domain.auth.service.SignupSessionService;
import com.scolock.BE_SCOLOCK.domain.auth.service.TokenService;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import com.scolock.BE_SCOLOCK.global.security.token.RefreshTokenCookieProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Agreement", description = "소셜 회원가입 필수 약관 동의")
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/agreements")
public class AgreementController {

    private final AuthService authService;
    private final SignupSessionService signupSessionService;
    private final TokenService tokenService;
    private final RefreshTokenCookieProvider refreshTokenCookieProvider;

    @Operation(
            summary = "필수 약관 동의 저장 및 회원가입 완료",
            description = "Google 인증 후 가입 세션을 유지하고 GET /auth/csrf 응답의 data.headerName 헤더에 data.token을 담아 전송합니다. "
                    + "두 항목 모두 동의하면 약관별 버전과 동의 시각을 저장하고 로그인 토큰을 발급합니다."
    )
    @PostMapping
    public ApiResponse<TokenResponse> agreeAndCompleteSignup(
            HttpServletRequest request,
            HttpServletResponse response,
            @Parameter(hidden = true) OAuth2AuthenticationToken authentication,
            @RequestBody AgreementRequest input
    ) {
        PendingSignup pending = currentSignup(request, authentication);

        User user = authService.completeSignup(
                pending,
                input.termsAgreed(),
                input.privacyAgreed()
        );

        TokenPair tokenPair = tokenService.issueTokens(user);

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

        // 회원가입 완료 후 OAuth2 임시 세션 무효화
        signupSessionService.invalidate(request);

        return ApiResponse.onSuccess(TokenResponse.from(tokenPair));
    }

    private PendingSignup currentSignup(HttpServletRequest request, OAuth2AuthenticationToken authentication) {
        PendingSignup pending = signupSessionService.get(request);
        var info = pending.socialUserInfo();
        if (!(authentication.getPrincipal() instanceof OidcUser principal)
                || !info.provider().name().equalsIgnoreCase(authentication.getAuthorizedClientRegistrationId())
                || !info.providerId().equals(principal.getSubject())) {
            signupSessionService.clear(request);
            throw new GeneralException(ErrorStatus.SIGNUP_SESSION_EXPIRED);
        }
        return pending;
    }

    public record AgreementRequest(
            @Schema(description = "서비스 이용약관 동의 여부", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean termsAgreed,
            @Schema(description = "개인정보 수집·이용 동의 여부", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
            boolean privacyAgreed
    ) {
    }
}
