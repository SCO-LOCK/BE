package com.scolock.BE_SCOLOCK.global.security.oauth2.mapper;

import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

public final class GoogleUserInfoMapper {

    private GoogleUserInfoMapper() {
    }

    public static SocialUserInfo from(OidcUser oidcUser) {
        return new SocialUserInfo(
                SocialProvider.GOOGLE,
                oidcUser.getSubject(),
                oidcUser.getEmail(),
                Boolean.TRUE.equals(oidcUser.getEmailVerified()),
                oidcUser.getFullName(),
                oidcUser.getPicture()
        );
    }
}