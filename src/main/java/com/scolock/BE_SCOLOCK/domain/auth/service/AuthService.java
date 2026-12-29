package com.scolock.BE_SCOLOCK.domain.auth.service;

import com.scolock.BE_SCOLOCK.domain.agreement.service.AgreementService;
import com.scolock.BE_SCOLOCK.domain.auth.dto.PendingSignup;
import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final AgreementService agreementService;
    private final Clock clock;

    @Transactional
    public Optional<User> login(SocialUserInfo info) {
        Optional<User> member = findUser(info).filter(User::isVerified);
        if (member.isEmpty()) {
            requireVerifiedGoogleEmail(info);
        }
        member.ifPresent(user -> user.updateLastLoginAt(clock.instant()));
        return member;
    }

    @Transactional
    public User completeSignup(PendingSignup pending, boolean termsAgreed, boolean privacyAgreed) {
        if (pending.isExpired(clock)) {
            throw new GeneralException(ErrorStatus.SIGNUP_SESSION_EXPIRED);
        }
        SocialUserInfo info = pending.socialUserInfo();
        requireVerifiedGoogleEmail(info);
        if (!termsAgreed || !privacyAgreed) {
            throw new GeneralException(ErrorStatus.REQUIRED_AGREEMENT_MISSING);
        }

        Optional<User> existing = findUser(info);
        if (existing.filter(User::isVerified).isPresent()) {
            throw new GeneralException(ErrorStatus.OPERATION_NOT_ALLOWED);
        }

        User user = existing.orElseGet(() -> userRepository.save(User.builder()
                .provider(info.provider())
                .providerId(info.providerId())
                .email(info.email())
                .displayName(info.displayName())
                .profileImageUrl(info.profileImageUrl())
                .build()));
        agreementService.recordSignupAgreements(user, termsAgreed, privacyAgreed,
                pending.termsVersion(), pending.privacyVersion());
        user.updateLastLoginAt(clock.instant());
        return user;
    }

    private Optional<User> findUser(SocialUserInfo info) {
        return userRepository.findByProviderAndProviderId(info.provider(), info.providerId());
    }

    private void requireVerifiedGoogleEmail(SocialUserInfo info) {
        if (info.provider() == SocialProvider.GOOGLE
                && (!info.emailVerified() || info.email() == null || info.email().isBlank())) {
            throw new GeneralException(ErrorStatus.EMAIL_NOT_VERIFIED);
        }
    }
}
