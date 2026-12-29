package com.scolock.BE_SCOLOCK.domain.user.controller;

import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    @GetMapping("/me")
    public ApiResponse<Long> getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.onSuccess(Long.valueOf(jwt.getSubject()));
    }
}
