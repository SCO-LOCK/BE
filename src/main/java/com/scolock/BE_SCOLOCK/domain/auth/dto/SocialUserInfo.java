package com.scolock.BE_SCOLOCK.domain.auth.dto;

import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import java.io.Serializable;

public record SocialUserInfo(
        SocialProvider provider,
        String providerId,
        String email,
        boolean emailVerified,
        String displayName,
        String profileImageUrl
) implements Serializable {
}