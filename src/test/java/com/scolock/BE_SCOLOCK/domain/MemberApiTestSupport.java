package com.scolock.BE_SCOLOCK.domain;

import com.scolock.BE_SCOLOCK.domain.auth.dto.TokenPair;
import com.scolock.BE_SCOLOCK.domain.auth.service.TokenService;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public abstract class MemberApiTestSupport {

    @Autowired private JdbcTemplate memberJdbc;
    @Autowired private UserRepository users;
    @Autowired private TokenService tokenService;

    protected void createMembers() {
        memberJdbc.update("""
                insert into users (id, provider, provider_id, verified, created_at, updated_at)
                values (1, 'GOOGLE', 'member-one', true, current_timestamp, current_timestamp),
                       (2, 'GOOGLE', 'member-two', true, current_timestamp, current_timestamp)
                """);
    }

    protected TokenPair login(long userId) {
        return tokenService.issueTokens(users.findById(userId).orElseThrow());
    }

    protected RequestPostProcessor asMember(long userId) {
        return withAccessToken(login(userId).accessToken());
    }

    protected RequestPostProcessor withAccessToken(String accessToken) {
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
            return request;
        };
    }
}
