package com.scolock.BE_SCOLOCK.domain.user.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.scolock.BE_SCOLOCK.domain.auth.service.AuthSessionService;
import com.scolock.BE_SCOLOCK.global.config.JwtConfig;
import com.scolock.BE_SCOLOCK.global.config.SecurityConfig;
import com.scolock.BE_SCOLOCK.global.security.exception.SecurityExceptionHandler;
import com.scolock.BE_SCOLOCK.global.security.jwt.JwtProperties;
import com.scolock.BE_SCOLOCK.global.security.jwt.JwtSessionValidator;
import com.scolock.BE_SCOLOCK.global.security.jwt.JwtTokenProvider;
import com.scolock.BE_SCOLOCK.global.security.oauth2.handler.OAuth2FailureHandler;
import com.scolock.BE_SCOLOCK.global.security.oauth2.handler.OAuth2SuccessHandler;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

@SpringJUnitWebConfig
@TestPropertySource(properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.issuer=scolock-test",
        "app.jwt.audience=scolock-api-test",
        "app.jwt.access-token-expiration=30m",
        "app.jwt.refresh-token-expiration=14d"
})
class UserControllerTest {

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({UserController.class, SecurityConfig.class, SecurityExceptionHandler.class,
            JwtConfig.class, JwtTokenProvider.class, JwtSessionValidator.class})
    static class WebConfig {
        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }
    }

    @MockitoBean AuthSessionService sessions;
    @MockitoBean OAuth2SuccessHandler successHandler;
    @MockitoBean OAuth2FailureHandler failureHandler;
    @MockitoBean ClientRegistrationRepository clients;

    @Autowired JwtTokenProvider tokens;

    private MockMvc mvc;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context, @Autowired FilterChainProxy security) {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
    }

    @Test
    void returnsAuthenticatedMemberIdEvenIfAnotherIdIsSupplied() throws Exception {
        UUID sessionId = UUID.randomUUID();
        when(sessions.isSessionActive(42L, sessionId)).thenReturn(true);
        String token = tokens.createAccessToken(42L, sessionId);

        mvc.perform(get("/me").param("userId", "99").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON200"))
                .andExpect(jsonPath("$.data").value(42));
    }

    @Test
    void rejectsMissingAccessToken() throws Exception {
        mvc.perform(get("/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("COMMON401"));

        verifyNoInteractions(sessions);
    }

    @Test
    void rejectsInactiveSessionEvenWithSignedAccessToken() throws Exception {
        UUID sessionId = UUID.randomUUID();
        String token = tokens.createAccessToken(42L, sessionId);
        when(sessions.isSessionActive(42L, sessionId)).thenReturn(false);

        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("COMMON401"));
    }

    @Test
    void rejectsExpiredAccessTokenBeforeSessionLookup(
            @Autowired JwtEncoder encoder, @Autowired JwtProperties properties, @Autowired Clock clock
    ) throws Exception {
        Clock past = Clock.offset(clock, Duration.ofHours(-1));
        String token = new JwtTokenProvider(encoder, properties, past)
                .createAccessToken(42L, UUID.randomUUID());

        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("COMMON401"));

        verifyNoInteractions(sessions);
    }
}
