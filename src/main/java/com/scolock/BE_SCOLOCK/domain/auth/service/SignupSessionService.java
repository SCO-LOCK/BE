package com.scolock.BE_SCOLOCK.domain.auth.service;

import com.scolock.BE_SCOLOCK.domain.auth.dto.PendingSignup;
import com.scolock.BE_SCOLOCK.domain.auth.dto.SocialUserInfo;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

@Service
public class SignupSessionService {

    private static final String PENDING_SIGNUP = "pendingSignup";

    public void save(HttpServletRequest request, SocialUserInfo socialUserInfo) {
        HttpSession session = request.getSession(true);
        session.setAttribute(PENDING_SIGNUP, PendingSignup.create(socialUserInfo));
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

        if (pendingSignup.isExpired()) {
            session.removeAttribute(PENDING_SIGNUP);
            throw new GeneralException(ErrorStatus.SIGNUP_SESSION_EXPIRED);
        }

        return pendingSignup;
    }

    public void clear(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.removeAttribute(PENDING_SIGNUP);
        }
    }
}