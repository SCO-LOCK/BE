package com.scolock.BE_SCOLOCK.domain.guest.repository;

import com.scolock.BE_SCOLOCK.domain.guest.entity.GuestUser;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuestUserRepository extends JpaRepository<GuestUser, Long> {

    // 일반적인 게스트 인증에서는 사용하지 않고, 기존 AiTaskGuard에서 사용자별 AI 작업 동시 실행을 제어할 때 사용할거임.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT g
            FROM GuestUser g
            WHERE g.id = :guestId
            """)
    Optional<GuestUser> findLockedById(@Param("guestId") Long guestId);
}