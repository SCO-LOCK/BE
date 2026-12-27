package com.scolock.BE_SCOLOCK.domain.agreement;

import static com.scolock.BE_SCOLOCK.domain.agreement.enums.AgreementType.PRIVACY_CONSENT;
import static com.scolock.BE_SCOLOCK.domain.agreement.enums.AgreementType.TERMS_OF_SERVICE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.scolock.BE_SCOLOCK.domain.agreement.entity.UserAgreement;
import com.scolock.BE_SCOLOCK.domain.agreement.repository.UserAgreementRepository;
import com.scolock.BE_SCOLOCK.domain.agreement.service.AgreementService;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:agreements")
@ActiveProfiles("test")
@Transactional
class AgreementServiceTests {

    @Autowired
    private AgreementService service;

    @Autowired
    private UserRepository users;

    @Autowired
    private UserAgreementRepository agreements;

    @Autowired
    private EntityManager entityManager;

    @Test
    void storesBothVersionsAtTheSameInstantForTheSigningUser() {
        User user = createUser("first");
        User other = createUser("second");

        service.recordSignupAgreements(user, true, true, "1.0", "2.1");
        entityManager.flush();
        entityManager.clear();

        assertThat(users.findById(user.getId()).orElseThrow().isVerified()).isTrue();
        assertThat(users.findById(other.getId()).orElseThrow().isVerified()).isFalse();
        var saved = agreements.findAll();
        assertThat(saved).extracting(UserAgreement::getAgreementType, UserAgreement::getAgreementVersion)
                .containsExactlyInAnyOrder(tuple(TERMS_OF_SERVICE, "1.0"), tuple(PRIVACY_CONSENT, "2.1"));
        assertThat(saved).extracting(UserAgreement::getAgreedAt)
                .doesNotContainNull().containsOnly(saved.getFirst().getAgreedAt());
        assertThat(agreements.existsByUserIdAndAgreementTypeAndAgreementVersion(user.getId(), TERMS_OF_SERVICE, "1.0"))
                .isTrue();
        assertThat(agreements.existsByUserIdAndAgreementTypeAndAgreementVersion(other.getId(), TERMS_OF_SERVICE, "1.0"))
                .isFalse();
    }

    @ParameterizedTest
    @CsvSource({"false,true", "true,false", "false,false"})
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void missingConsentRollsBackSignup(boolean terms, boolean privacy, @Autowired TransactionTemplate transaction) {
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            User user = createUser("incomplete");
            service.recordSignupAgreements(user, terms, privacy, "1.0", "1.0");
        })).isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getCode()).isEqualTo(ErrorStatus.REQUIRED_AGREEMENT_MISSING));

        assertThat(users.findByProviderAndProviderId(SocialProvider.GOOGLE, "incomplete")).isEmpty();
        assertThat(agreements.count()).isZero();
    }

    @Test
    void preservesHistoryAndRejectsDuplicateVersionsForTheSameUserAndType() {
        User user = createUser("first");
        service.recordSignupAgreements(user, true, true, "1.0", "1.0");
        agreements.saveAndFlush(new UserAgreement(user, TERMS_OF_SERVICE, "2.0", Instant.now()));
        assertThat(agreements.count()).isEqualTo(3);

        assertThatThrownBy(() -> agreements.saveAndFlush(
                new UserAgreement(user, TERMS_OF_SERVICE, "1.0", Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsBlankVersionBeforeSavingEitherAgreement() {
        User user = createUser("first");
        assertThatThrownBy(() -> service.recordSignupAgreements(user, true, true, "1.0", " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(user.isVerified()).isFalse();
        assertThat(agreements.count()).isZero();
    }

    private User createUser(String subject) {
        return users.save(User.builder().provider(SocialProvider.GOOGLE).providerId(subject).build());
    }
}
