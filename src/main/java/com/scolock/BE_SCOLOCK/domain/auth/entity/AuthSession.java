package com.scolock.BE_SCOLOCK.domain.auth.entity;

import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "auth_sessions", indexes = {@Index(name = "idx_auth_sessions_user_id", columnList = "user_id")},
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_auth_sessions_refresh_token_hash", columnNames = "refresh_token_hash")})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthSession extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "refresh_token_hash", nullable = false, length = 64)
    private String refreshTokenHash;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Builder
    private AuthSession(
            User user,
            String refreshTokenHash,
            Instant expiresAt
    ) {
        this.user = Objects.requireNonNull(user, "user");
        this.refreshTokenHash = validateTokenHash(refreshTokenHash);
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isActive(Instant now) {
        return !isRevoked() && !isExpired(now);
    }

    public void revoke(Instant now) {
        if (!isRevoked()) {
            this.revokedAt = Objects.requireNonNull(now, "now");
        }
    }

    public void rotateRefreshToken(String newTokenHash, Instant now) {
        if (!isActive(now)) {
            throw new IllegalStateException("유효하지 않은 세션의 토큰은 재발급할 수 없습니다.");
        }
        this.refreshTokenHash = validateTokenHash(newTokenHash);
    }

    private static String validateTokenHash(String tokenHash) {
        if (tokenHash == null || !tokenHash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("유효하지 않은 Refresh Token 해시입니다.");
        }
        return tokenHash;
    }
}