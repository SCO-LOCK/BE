package com.scolock.BE_SCOLOCK.global.config;

import com.scolock.BE_SCOLOCK.global.security.jwt.JwtProperties;
import com.scolock.BE_SCOLOCK.global.security.jwt.JwtSessionValidator;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String secret) {
        byte[] keyBytes = Base64.getDecoder().decode(secret);

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT Secret Key는 최소 32바이트 이상이어야 합니다.");
        }

        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSecretKey)
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            JwtProperties properties,
            Clock clock,
            JwtSessionValidator jwtSessionValidator
    ) {
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                        .macAlgorithm(MacAlgorithm.HS256)
                        .build();

        JwtTimestampValidator timestampValidator =
                new JwtTimestampValidator(Duration.ZERO);

        timestampValidator.setClock(clock);
        timestampValidator.setAllowEmptyExpiryClaim(false);

        OAuth2TokenValidator<Jwt> defaultValidator =
                new DelegatingOAuth2TokenValidator<>(
                        timestampValidator,
                        new JwtIssuerValidator(properties.issuer()),
                        new JwtAudienceValidator(properties.audience())
                );

        decoder.setJwtValidator(jwt -> {
            OAuth2TokenValidatorResult result =
                    defaultValidator.validate(jwt);

            if (result.hasErrors()) {
                return result;
            }

            return jwtSessionValidator.validate(jwt);
        });

        return decoder;
    }
}