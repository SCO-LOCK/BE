package com.scolock.BE_SCOLOCK.domain.user.entity;

import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import com.scolock.BE_SCOLOCK.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_provider_provider_id", columnNames = {"provider", "provider_id"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SocialProvider provider;

    @Column(name = "provider_id", nullable = false)
    private String providerId;

    @Column(name = "email", length = 254)
    private String email;

    // 서비스 이용약관과 개인정보 수집·이용에 모두 동의했는지 나타낸다.
    @Column(name = "verified", nullable = false)
    private boolean verified;

    @Column(name = "display_name", length = 100)
    private String displayName;

    @Column(name = "profile_image_url", length = 1024)
    private String profileImageUrl;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Builder
    private User(
            SocialProvider provider,
            String providerId,
            String email,
            String displayName,
            String profileImageUrl
    ) {
        this.provider = Objects.requireNonNull(provider, "provider");
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        this.email = email;
        this.displayName = displayName;
        this.profileImageUrl = profileImageUrl;
    }

    public void completeAgreement() {
        this.verified = true;
    }

    public void updateLastLoginAt(Instant loginAt) {
        this.lastLoginAt = Objects.requireNonNull(loginAt, "loginAt");
    }

}
