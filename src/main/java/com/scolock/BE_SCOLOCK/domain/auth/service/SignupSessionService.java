package com.scolock.BE_SCOLOCK.domain.auth.service;

import com.scolock.BE_SCOLOCK.domain.auth.dto.PendingSignup;
import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class SignupSessionService {

    private static final String PENDING_SIGNUP = "pendingSignup";

    private final String termsVersion;
    private final String privacyVersion;
    private final Clock clock;

    public SignupSessionService(@Value("${app.agreements.terms-version}") String termsVersion,
                                @Value("${app.agreements.privacy-version}") String privacyVersion,
                                Clock clock) {
        this.termsVersion = termsVersion;
        this.privacyVersion = privacyVersion;
        this.clock = clock;
    }

    public void save(HttpServletRequest request, SocialUserInfo socialUserInfo) {
        HttpSession session = request.getSession(true);
        session.setAttribute(PENDING_SIGNUP,
                PendingSignup.create(socialUserInfo, termsVersion, privacyVersion, clock));
    }

    public PendingSignup get(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session == null) {
            throw new GeneralException(ErrorStatus.SIGNUP_SESSION_EXPIRED);
        }

        Object attribute = session.getAttribute(PENDING_SIGNUP);

        if (!(attribute instanceof PendingSignup pendingSignup)) {
            throw new GeneralException(
                    ErrorStatus.SIGNUP_SESSION_EXPIRED
            );
        }

        if (pendingSignup.isExpired(clock)
                || !termsVersion.equals(pendingSignup.termsVersion())
                || !privacyVersion.equals(pendingSignup.privacyVersion())) {
            session.removeAttribute(PENDING_SIGNUP);
            throw new GeneralException(ErrorStatus.SIGNUP_SESSION_EXPIRED);
        }

        return pendingSignup;
    }

    public void invalidate(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }
    }

    public void clear(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.removeAttribute(PENDING_SIGNUP);
        }
    }
}