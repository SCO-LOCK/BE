package com.scolock.BE_SCOLOCK.global.config.guest;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.DefaultCookieSerializer;

@Configuration(proxyBeanMethods = false)
public class GuestSessionCookieConfig {

    @Bean
    DefaultCookieSerializer guestSessionCookieSerializer(
            @Value("${app.guest.cookie-secure:true}") boolean secure,
            @Value("${app.guest.cookie-same-site:Lax}") String sameSite) {
        var cookie = new DefaultCookieSerializer();
        cookie.setCookieName("SCOLOCK_SESSION");
        cookie.setCookiePath("/");
        cookie.setUseHttpOnlyCookie(true);
        cookie.setUseSecureCookie(secure);
        cookie.setSameSite(sameSite);
        cookie.setCookieMaxAge(Math.toIntExact(Duration.ofDays(7).toSeconds()));
        return cookie;
    }
}