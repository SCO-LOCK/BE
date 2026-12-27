package com.scolock.BE_SCOLOCK.domain.agreement.service;

import com.scolock.BE_SCOLOCK.domain.agreement.entity.UserAgreement;
import com.scolock.BE_SCOLOCK.domain.agreement.enums.AgreementType;
import com.scolock.BE_SCOLOCK.domain.agreement.repository.UserAgreementRepository;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AgreementService {

    private final UserAgreementRepository userAgreementRepository;
    private final Clock clock;

    // 가입 시 서버가 사용자에게 제시한 약관 버전을 회원 생성과 같은 트랜잭션에서 기록한다.
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordSignupAgreements(User user, boolean termsAgreed, boolean privacyAgreed, String termsVersion,
                                       String privacyVersion) {
        if (!termsAgreed || !privacyAgreed) {
            throw new GeneralException(ErrorStatus.REQUIRED_AGREEMENT_MISSING);
        }

        Instant agreedAt = clock.instant();
        List<UserAgreement> required = List.of(
                new UserAgreement(user, AgreementType.TERMS_OF_SERVICE, termsVersion, agreedAt),
                new UserAgreement(user, AgreementType.PRIVACY_CONSENT, privacyVersion, agreedAt)
        );
        // 이전에 한쪽 약관만 기록한 회원도 기존 동의 시각을 보존한다.
        userAgreementRepository.saveAll(required.stream()
                .filter(agreement -> !userAgreementRepository.existsByUserIdAndAgreementTypeAndAgreementVersion(
                        user.getId(), agreement.getAgreementType(), agreement.getAgreementVersion()))
                .toList());
        user.completeAgreement();
    }
}
