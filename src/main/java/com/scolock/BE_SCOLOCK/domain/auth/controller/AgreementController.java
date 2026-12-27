package com.scolock.BE_SCOLOCK.domain.auth.controller;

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
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/agreements")
public class AgreementController {

    private final AuthService authService;
    private final SignupSessionService signupSessionService;
    private final TokenService tokenService;
    private final RefreshTokenCookieProvider refreshTokenCookieProvider;

    @GetMapping
    public ApiResponse<AgreementInfo> get(HttpServletRequest request, OAuth2AuthenticationToken authentication,
                                          CsrfToken csrf) {
        PendingSignup pending = currentSignup(request, authentication);
        return ApiResponse.onSuccess(new AgreementInfo(pending.termsVersion(), pending.privacyVersion(),
                csrf.getHeaderName(), csrf.getToken()));
    }

    @PostMapping
    public ApiResponse<Void> agree(HttpServletRequest request, OAuth2AuthenticationToken authentication,
                                   @RequestBody AgreementRequest input) {
        PendingSignup pending = currentSignup(request, authentication);
        authService.completeSignup(pending, input.termsAgreed(), input.privacyAgreed());
        signupSessionService.clear(request);
        return ApiResponse.onSuccess(null);
    }

    @PostMapping
    public ApiResponse<TokenResponse> agree(
            HttpServletRequest request,
            HttpServletResponse response,
            OAuth2AuthenticationToken authentication,
            @RequestBody AgreementRequest input
    ) {
        PendingSignup pending = currentSignup(request, authentication);
        // 회원가입 및 약관 동의 완료
        User user = authService.completeSignup(
                pending,
                input.termsAgreed(),
                input.privacyAgreed()
        );
        // AT 및 RT 발급
        TokenPair tokenPair = tokenService.issueTokens(user);
        // RT 쿠키 생성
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

        // 임시 회원가입 정보 제거
        signupSessionService.clear(request);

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

    public record AgreementInfo(String termsVersion, String privacyVersion, String csrfHeader, String csrfToken) {
    }

    public record AgreementRequest(boolean termsAgreed, boolean privacyAgreed) {
    }
}
