package com.scolock.BE_SCOLOCK.domain.guest.repository;

import com.scolock.BE_SCOLOCK.domain.guest.entity.GuestUser;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuestUserRepository extends JpaRepository<GuestUser, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT g
            FROM GuestUser g
            WHERE g.id = :guestId
            """)
    Optional<GuestUser> findLockedById(@Param("guestId") Long guestId);
}