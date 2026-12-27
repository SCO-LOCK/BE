package com.scolock.BE_SCOLOCK.domain.agreement.entity;

import com.scolock.BE_SCOLOCK.domain.agreement.enums.AgreementType;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "user_agreements", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_agreements_user_type_version",
                columnNames = {"user_id", "agreement_type", "agreement_version"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAgreement {

    private static final int MAX_VERSION_LENGTH = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "agreement_type", nullable = false, updatable = false)
    private AgreementType agreementType;

    @Column(name = "agreement_version", nullable = false, updatable = false, length = MAX_VERSION_LENGTH)
    private String agreementVersion;

    @Column(name = "agreed_at", nullable = false, updatable = false)
    private Instant agreedAt;

    public UserAgreement(User user, AgreementType agreementType, String agreementVersion, Instant agreedAt) {
        this.user = Objects.requireNonNull(user, "user");
        this.agreementType = Objects.requireNonNull(agreementType, "agreementType");
        if (agreementVersion == null || agreementVersion.isBlank() || agreementVersion.length() > MAX_VERSION_LENGTH) {
            throw new IllegalArgumentException("약관 버전은 1~10자여야 합니다.");
        }
        this.agreementVersion = agreementVersion;
        this.agreedAt = Objects.requireNonNull(agreedAt, "agreedAt");
    }
}
