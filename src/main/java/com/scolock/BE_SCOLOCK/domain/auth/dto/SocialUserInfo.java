package com.scolock.BE_SCOLOCK.domain.auth.dto;

import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;

public record SocialUserInfo(
        SocialProvider provider,
        String providerId,
        String email,
        String displayName,
        String profileImageUrl
) {
}