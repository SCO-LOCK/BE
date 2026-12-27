package com.scolock.BE_SCOLOCK.domain.auth.service;

import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;

    @Transactional
    public Optional<User> login(SocialUserInfo socialUserInfo) {
        Optional<User> user = userRepository.findByProviderAndProviderId(socialUserInfo.provider(),
                socialUserInfo.providerId());

        user.ifPresent(existingUser -> existingUser.updateLastLoginAt(Instant.now()));

        return user;
    }

    private User register(SocialUserInfo socialUserInfo, Instant loginAt) {
        User user = User.builder()
                .provider(socialUserInfo.provider())
                .providerId(socialUserInfo.providerId())
                .email(socialUserInfo.email())
                .displayName(socialUserInfo.displayName())
                .profileImageUrl(socialUserInfo.profileImageUrl())
                .build();
        user.updateLastLoginAt(loginAt);
        return userRepository.save(user);
    }
}