package com.scolock.BE_SCOLOCK.domain.auth.repository;

import com.scolock.BE_SCOLOCK.domain.auth.entity.AuthSession;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {

    Optional<AuthSession> findByRefreshTokenHash(String refreshTokenHash);

    Optional<AuthSession> findByIdAndUserId(UUID id, Long userId);

    List<AuthSession> findAllByUserIdAndRevokedAtIsNull(Long userId);
}