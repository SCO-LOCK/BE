package com.scolock.BE_SCOLOCK.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.scolock.BE_SCOLOCK.domain.auth.service.AuthSessionService;
import java.util.UUID;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class JwtSessionValidatorTest {

    @Mock AuthSessionService sessions;
    @InjectMocks JwtSessionValidator validator;

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void acceptsOnlyActiveSessions(boolean active) {
        UUID sessionId = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "HS256")
                .subject("42").claim("sid", sessionId.toString()).build();
        when(sessions.isSessionActive(42L, sessionId)).thenReturn(active);

        assertThat(validator.validate(jwt).hasErrors()).isEqualTo(!active);
    }

    @ParameterizedTest
    @CsvSource({
            ", 550e8400-e29b-41d4-a716-446655440000",
            "invalid, 550e8400-e29b-41d4-a716-446655440000",
            "0, 550e8400-e29b-41d4-a716-446655440000",
            "42,",
            "42, invalid",
            "42, 1-1-1-1-1"
    })
    void rejectsMissingOrMalformedClaimsBeforeSessionLookup(String subject, String sessionId) {
        var builder = Jwt.withTokenValue("test").header("alg", "HS256").claim("test", true);
        if (subject != null) {
            builder.subject(subject);
        }
        if (sessionId != null) {
            builder.claim("sid", sessionId);
        }

        assertThat(validator.validate(builder.build()).hasErrors()).isTrue();
        verifyNoInteractions(sessions);
    }
}
