package com.scolock.BE_SCOLOCK.domain.guest.service;

import com.scolock.BE_SCOLOCK.domain.guest.entity.GuestUser;
import com.scolock.BE_SCOLOCK.domain.guest.repository.GuestUserRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GuestSessionService {

    private static final String GUEST_USER_ID = "guestUserId";
    private static final Duration SESSION_TTL = Duration.ofDays(7);

    private final GuestUserRepository guestUserRepository;
    private final Clock clock = Clock.systemUTC();

    public void start(HttpServletRequest request) {
        // 1. 유효한 기존 게스트 세션이 있으면 재사용
        if (findGuestId(request) != null) {
            return;
        }
        // 2. 인증되지 않은 기존 세션이 있다면 제거
        HttpSession previousSession = request.getSession(false);
        if (previousSession != null) {
            previousSession.invalidate();
        }
        // 3. 신규 게스트 사용자 생성
        GuestUser guest = guestUserRepository.save(GuestUser.create());
        // 4. 세션에 게스트 사용자 ID 저장
        request.getSession(true).setAttribute(GUEST_USER_ID, guest.getId());
    }

    public Long requireGuestId(HttpServletRequest request) {
        Long guestId = findGuestId(request);
        if (guestId == null) {
            throw new GeneralException(ErrorStatus.UNAUTHORIZED);
        }
        return guestId;
    }

    private Long findGuestId(HttpServletRequest request) {
        // 1. 세션이 없다면 신규 생성하지 않음
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        // 2. 최초 생성 시점을 기준으로 만료 시간 계산
        Instant createdAt = Instant.ofEpochMilli(session.getCreationTime());
        Instant expiresAt = createdAt.plus(SESSION_TTL);
        // 3. 최초 발급 이후 7일이 지나면 세션 제거
        if (!clock.instant().isBefore(expiresAt)) {
            session.invalidate();
            return null;
        }
        // 4. 세션에 저장된 게스트 ID 조회
        Object attribute = session.getAttribute(GUEST_USER_ID);
        if (!(attribute instanceof Long guestId)) {
            return null;
        }
        // 5. DB에 실제 게스트 사용자가 존재하는지 검증
        if (!guestUserRepository.existsById(guestId)) {
            session.invalidate();
            return null;
        }
        return guestId;
    }
}