package com.scolock.BE_SCOLOCK.domain.criteria.controller;

import com.scolock.BE_SCOLOCK.domain.criteria.dto.CreateExtractionResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaExtractionService;
import com.scolock.BE_SCOLOCK.domain.guest.service.GuestSessionService;
import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Criteria")
@RestController
@RequiredArgsConstructor
public class CriteriaExtractionController {
    private final GuestSessionService guestSessionService;
    private final CriteriaExtractionService criteriaExtractionService;

    @Operation(summary = "프로젝트 AI 제작 기준 추출 실행",
            description = "최신 제작 기준 초안의 원문과 첨부 자료를 비동기로 분석합니다. 요청 본문 없이 호출하며, "
                    + "상태 및 결과 조회에 사용할 추출 실행 ID를 반환합니다. 같은 제출을 재전송할 때는 동일한 Idempotency-Key를 사용합니다.")
    @PostMapping("/projects/{projectId}/criteria/extractions")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<CreateExtractionResponse> create(
            HttpServletRequest servletRequest,
            @PathVariable @Positive(message = "프로젝트 ID는 양수여야 합니다.") Long projectId,
            @RequestHeader(value = "Idempotency-Key", required = false) @Size(min = 1, max = 128) String key) {
        Long guestUserId = guestSessionService.requireGuestId(servletRequest);
        Long id = criteriaExtractionService.create(projectId, guestUserId, key);
        return ApiResponse.onAccepted(new CreateExtractionResponse(id));
    }

    @Operation(summary = "프로젝트 AI 제작 기준 추출 상태 및 결과 조회",
            description = "추출 실행 ID로 상태를 조회합니다. COMPLETED이면 검토·수정할 후보 목록을 반환하고, FAILED이면 실패 사유를 반환합니다.")
    @GetMapping("/projects/{projectId}/criteria/extractions/{extractionRunId}")
    public ApiResponse<ExtractionResponse> getExtraction(
            HttpServletRequest servletRequest,
            @PathVariable @Positive(message = "프로젝트 ID는 양수여야 합니다.") Long projectId,
            @PathVariable @Positive(message = "추출 실행 ID는 양수여야 합니다.") Long extractionRunId) {
        Long guestUserId = guestSessionService.requireGuestId(servletRequest);
        return ApiResponse.onSuccess(criteriaExtractionService.getExtraction(projectId, extractionRunId, guestUserId));
    }
}
