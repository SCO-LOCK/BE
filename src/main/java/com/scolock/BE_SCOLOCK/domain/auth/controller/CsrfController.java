package com.scolock.BE_SCOLOCK.domain.auth.controller;

import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class CsrfController {

    @GetMapping("/csrf")
    public ApiResponse<CsrfResponse> getCsrfToken(CsrfToken csrfToken) {
        return ApiResponse.onSuccess(
                new CsrfResponse(
                        csrfToken.getHeaderName(),
                        csrfToken.getToken()
                )
        );
    }

    public record CsrfResponse(
            String headerName,
            String token
    ) {
    }
}