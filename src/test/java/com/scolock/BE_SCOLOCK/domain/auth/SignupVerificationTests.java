package com.scolock.BE_SCOLOCK.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.scolock.BE_SCOLOCK.domain.agreement.entity.UserAgreement;
import com.scolock.BE_SCOLOCK.domain.agreement.enums.AgreementType;
import com.scolock.BE_SCOLOCK.domain.agreement.repository.UserAgreementRepository;
import com.scolock.BE_SCOLOCK.domain.auth.dto.PendingSignup;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthService;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import com.scolock.BE_SCOLOCK.global.security.oauth2.handler.OAuth2SuccessHandler;
import com.scolock.BE_SCOLOCK.global.security.oauth2.mapper.GoogleUserInfoMapper;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:tc:mysql:8.4.0:///signup",
        "app.agreements.terms-version=1.0",
        "app.agreements.privacy-version=2.0"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SignupVerificationTests {

    @Autowired private OAuth2SuccessHandler handler;
    @Autowired private AuthService auth;
    @Autowired private Clock clock;
    @Autowired private UserRepository users;
    @Autowired private UserAgreementRepository agreements;
    @Autowired private MockMvc mvc;
    @Autowired private SessionRepository<?> sessions;

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = false)
    void missingOrFalseEmailVerificationRejectsNewAccount(Boolean emailVerified) throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(request, response, google("unverified", emailVerified));

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:3000/login/error");
        assertThat(response.getCookie("refreshToken")).isNull();
        assertThat(request.getSession(false)).isNull();
        assertThat(users.findByProviderAndProviderId(SocialProvider.GOOGLE, "unverified")).isEmpty();
    }

    @Test
    void failedGoogleCallbackRedirectsToLoginError() throws Exception {
        mvc.perform(get("/login/oauth2/code/google")
                        .param("error", "access_denied").param("state", "expired"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost:3000/login/error"));
    }

    @Test
    void signupPreservesPendingSessionUntilBothAgreementsAreAccepted() throws Exception {
        var google = google("new-user", true);
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(request, response, google);
        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:3000/signup/agreements");
        assertThat(response.getCookie("refreshToken")).isNull();
        assertThat(users.findByProviderAndProviderId(SocialProvider.GOOGLE, "new-user")).isEmpty();

        var pending = (PendingSignup) request.getSession().getAttribute("pendingSignup");
        assertThat(pending.socialUserInfo().emailVerified()).isTrue();
        var cookie = signupCookie(sessions, google, pending);
        assertThat(pending.termsVersion()).isEqualTo("1.0");
        assertThat(pending.privacyVersion()).isEqualTo("2.0");
        var body = mvc.perform(get("/auth/csrf").cookie(cookie))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String header = JsonPath.read(body, "$.data.headerName");
        String csrf = JsonPath.read(body, "$.data.token");
        String agree = """
                {"termsAgreed": true, "privacyAgreed": true}
                """;

        mvc.perform(post("/auth/agreements").cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON).content(agree))
                .andExpect(status().isForbidden());
        mvc.perform(post("/auth/agreements").cookie(cookie).header(header, csrf)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"termsAgreed": true, "privacyAgreed": false}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH400_1"));
        assertThat(users.findByProviderAndProviderId(SocialProvider.GOOGLE, "new-user")).isEmpty();

        var signup = mvc.perform(post("/auth/agreements").cookie(cookie).header(header, csrf)
                        .contentType(MediaType.APPLICATION_JSON).content(agree))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andReturn().getResponse();
        assertThat(signup.getCookie("refreshToken")).isNotNull();
        var member = users.findByProviderAndProviderId(SocialProvider.GOOGLE, "new-user").orElseThrow();
        assertThat(member.isVerified()).isTrue();
        assertThat(member.getLastLoginAt()).isNotNull();
        assertThat(agreements.existsByUserIdAndAgreementTypeAndAgreementVersion(
                member.getId(), AgreementType.TERMS_OF_SERVICE, "1.0")).isTrue();
        assertThat(agreements.existsByUserIdAndAgreementTypeAndAgreementVersion(
                member.getId(), AgreementType.PRIVACY_CONSENT, "2.0")).isTrue();
        String sessionId = new String(Base64.getDecoder().decode(cookie.getValue()), StandardCharsets.UTF_8);
        assertThat(sessions.findById(sessionId)).isNull();
    }

    @Test
    void existingMemberReceivesOnlyRefreshCookieAndCompletesLoginFromCallback() throws Exception {
        var member = User.builder().provider(SocialProvider.GOOGLE).providerId("returning").build();
        member.completeAgreement();
        users.save(member);

        var request = new MockHttpServletRequest();
        request.getSession(true);
        var response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(request, response, google("returning", true));

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:3000/auth/callback");
        assertThat(response.getContentAsString()).isEmpty();
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(request.getSession(false)).isNull();
        Cookie refresh = response.getCookie("refreshToken");
        assertThat(refresh).isNotNull();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getPath()).isEqualTo("/auth");

        var csrfResponse = mvc.perform(get("/auth/csrf").cookie(refresh))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        Cookie session = csrfResponse.getCookie("SCOLOCK_SESSION");
        assertThat(session).isNotNull();
        String header = JsonPath.read(csrfResponse.getContentAsString(), "$.data.headerName");
        String csrf = JsonPath.read(csrfResponse.getContentAsString(), "$.data.token");

        mvc.perform(post("/auth/refresh").cookie(session, refresh))
                .andExpect(status().isForbidden());
        var tokens = mvc.perform(post("/auth/refresh").cookie(session, refresh).header(header, csrf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andReturn().getResponse();
        Cookie rotated = tokens.getCookie("refreshToken");
        assertThat(rotated).isNotNull();
        assertThat(rotated.getValue()).isNotEqualTo(refresh.getValue());
        String accessToken = JsonPath.read(tokens.getContentAsString(), "$.data.accessToken");
        assertThat(accessToken).isNotBlank();
        mvc.perform(get("/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(member.getId().intValue()));
    }

    @Test
    void incompleteMemberFinishesConsentWithoutDuplicateAccountOrHistory() {
        var member = users.save(User.builder().provider(SocialProvider.GOOGLE).providerId("partial").build());
        agreements.save(new UserAgreement(member, AgreementType.TERMS_OF_SERVICE, "1.0", Instant.now()));
        var info = GoogleUserInfoMapper.from((DefaultOidcUser) google("partial", true).getPrincipal());
        assertThat(auth.login(info)).isEmpty();
        assertThat(users.findById(member.getId()).orElseThrow().getLastLoginAt()).isNull();
        var saved = auth.completeSignup(PendingSignup.create(info, "1.0", "2.0", clock), true, true);
        assertThat(saved.getId()).isEqualTo(member.getId());
        assertThat(auth.login(info)).get().extracting(User::isVerified).isEqualTo(true);
    }

    @Test
    void cannotBypassEmailVerificationAtSignup() {
        var info = GoogleUserInfoMapper.from((DefaultOidcUser) google("unconfirmed", false).getPrincipal());
        var pending = PendingSignup.create(info, "1.0", "2.0", clock);
        assertThatThrownBy(() -> auth.completeSignup(pending, true, true))
                .isInstanceOfSatisfying(GeneralException.class, error ->
                        assertThat(error.getCode()).isEqualTo(ErrorStatus.EMAIL_NOT_VERIFIED));
        assertThat(users.findByProviderAndProviderId(info.provider(), info.providerId())).isEmpty();
    }

    private OAuth2AuthenticationToken google(String subject, Boolean emailVerified) {
        var builder = OidcIdToken.withTokenValue("test").subject(subject).claim("email", "user@example.org");
        if (emailVerified != null) {
            builder.claim("email_verified", emailVerified);
        }
        var principal = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")), builder.build());
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
    }

    private <S extends Session> Cookie signupCookie(SessionRepository<S> repository,
                                                    OAuth2AuthenticationToken google, PendingSignup pending) {
        S session = repository.createSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(google));
        session.setAttribute("pendingSignup", pending);
        repository.save(session);
        return new Cookie("SCOLOCK_SESSION", Base64.getEncoder().encodeToString(
                session.getId().getBytes(StandardCharsets.UTF_8)));
    }
}
