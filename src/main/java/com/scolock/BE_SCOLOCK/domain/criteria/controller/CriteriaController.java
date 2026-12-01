package com.scolock.BE_SCOLOCK.domain.criteria.controller;

import com.scolock.BE_SCOLOCK.domain.criteria.dto.CriteriaListResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaItemService;
import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Criteria", description = "제작 기준 관련 API")
@RestController
@RequiredArgsConstructor
public class CriteriaController {

    // TODO: 로그인 구현 후 인증된 사용자의 ID로 교체
    private static final Long TEMPORARY_USER_ID = 1L;

    private final CriteriaItemService criteriaItemService;

    @Operation(summary = "제작 기준 목록 조회",
            description = "내 프로젝트의 최신 제작 기준 버전과 표시 순서대로 정렬된 항목을 반환합니다. 초안도 조회할 수 있습니다.")
    @GetMapping("/projects/{projectId}/criteria")
    public ApiResponse<CriteriaListResponse> list(
            @PathVariable("projectId") @Positive(message = "프로젝트 ID는 양수여야 합니다.") Long projectId) {
        return ApiResponse.onSuccess(criteriaItemService.getLatestCriteriaItems(projectId, TEMPORARY_USER_ID));
    }
}
