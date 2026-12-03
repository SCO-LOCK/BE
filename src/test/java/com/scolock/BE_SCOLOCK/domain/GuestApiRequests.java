package com.scolock.BE_SCOLOCK.domain;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.http.HttpHeaders;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public final class GuestApiRequests {

    private GuestApiRequests() {
    }

    public static <S extends Session> RequestPostProcessor asGuest(SessionRepository<S> sessions, Long guestUserId) {
        return request -> {
            var session = sessions.createSession();
            session.setAttribute("guestUserId", guestUserId);
            sessions.save(session);

            String cookie = Base64.getEncoder().encodeToString(
                    session.getId().getBytes(StandardCharsets.UTF_8));
            request.setCookies(new Cookie("SCOLOCK_SESSION", cookie));
            request.addHeader(HttpHeaders.ORIGIN, "http://localhost:3000");
            return request;
        };
    }
}
