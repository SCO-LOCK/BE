package com.scolock.BE_SCOLOCK.global.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.DefaultCookieSerializer;

@Configuration(proxyBeanMethods = false)
public class SessionCookieConfig {

    @Bean
    public DefaultCookieSerializer sessionCookieSerializer(
            @Value("${app.session-cookie.secure:true}") boolean secure,
            @Value("${app.session-cookie.same-site:Lax}") String sameSite
    ) {
        DefaultCookieSerializer cookie = new DefaultCookieSerializer();

        cookie.setCookieName("SCOLOCK_SESSION");
        cookie.setCookiePath("/");
        cookie.setUseHttpOnlyCookie(true);
        cookie.setUseSecureCookie(secure);
        cookie.setSameSite(sameSite);

        return cookie;
    }
}