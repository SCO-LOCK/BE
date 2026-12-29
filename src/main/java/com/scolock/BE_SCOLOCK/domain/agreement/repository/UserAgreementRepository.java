package com.scolock.BE_SCOLOCK.domain.agreement.repository;

import com.scolock.BE_SCOLOCK.domain.agreement.entity.UserAgreement;
import com.scolock.BE_SCOLOCK.domain.agreement.enums.AgreementType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAgreementRepository extends JpaRepository<UserAgreement, Long> {

    boolean existsByUserIdAndAgreementTypeAndAgreementVersion(
            Long userId, AgreementType agreementType, String agreementVersion);
}
