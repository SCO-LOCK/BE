package com.scolock.BE_SCOLOCK.domain.guest.controller;

import com.scolock.BE_SCOLOCK.domain.guest.service.GuestSessionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Guest-Login", description = "게스트로그인 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/guest")
public class GuestSessionController {

    private final GuestSessionService guestSessionService;

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void startGuestSession(HttpServletRequest request) {
        guestSessionService.start(request);
    }
}