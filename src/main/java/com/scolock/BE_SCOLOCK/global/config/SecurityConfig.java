package com.scolock.BE_SCOLOCK.global.config;

import com.scolock.BE_SCOLOCK.global.security.exception.SecurityExceptionHandler;
import com.scolock.BE_SCOLOCK.global.security.oauth2.handler.OAuth2FailureHandler;
import com.scolock.BE_SCOLOCK.global.security.oauth2.handler.OAuth2SuccessHandler;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    // OAuth2 로그인 및 약관 동의
    @Bean
    @Order(1)
    public SecurityFilterChain oauth2SecurityFilterChain(
            HttpSecurity http,
            OAuth2SuccessHandler successHandler,
            OAuth2FailureHandler failureHandler,
            SecurityExceptionHandler securityExceptionHandler
    ) throws Exception {
        http.securityMatcher("/oauth2/**", "/login/**", "/auth/agreements")
                .cors(Customizer.withDefaults())
                .csrf(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/oauth2/**", "/login/**"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(
                                (request, response, e) ->
                                        securityExceptionHandler.unauthorized(response)
                        )
                        .accessDeniedHandler(securityExceptionHandler)
                )
                .oauth2Login(oauth2 -> oauth2
                        .successHandler(successHandler)
                        .failureHandler(failureHandler)
                );

        return http.build();
    }

    // RT 쿠키 기반 인증 API
    @Bean
    @Order(2)
    public SecurityFilterChain cookieSecurityFilterChain(
            HttpSecurity http,
            SecurityExceptionHandler securityExceptionHandler
    ) throws Exception {

        http.securityMatcher("/auth/csrf", "/auth/refresh", "/auth/logout")
                .cors(Customizer.withDefaults())
                .csrf(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/auth/csrf")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/refresh", "/auth/logout")
                        .permitAll()
                        .anyRequest().denyAll()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(
                                (request, response, e) ->
                                        securityExceptionHandler.unauthorized(response)
                        )
                        .accessDeniedHandler(securityExceptionHandler)
                );

        return http.build();
    }

    // JWT 기반 회원 API
    @Bean
    @Order(3)
    public SecurityFilterChain jwtSecurityFilterChain(
            HttpSecurity http,
            SecurityExceptionHandler securityExceptionHandler
    ) throws Exception {

        http.cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()

                        .requestMatchers(HttpMethod.GET, "/health")
                        .permitAll()

                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(securityExceptionHandler)
                        .accessDeniedHandler(securityExceptionHandler)
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(securityExceptionHandler)
                        .accessDeniedHandler(securityExceptionHandler)
                );

        return http.build();
    }
}
