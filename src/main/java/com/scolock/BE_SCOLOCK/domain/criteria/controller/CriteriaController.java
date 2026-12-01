package com.scolock.BE_SCOLOCK.domain.criteria.controller;

import com.scolock.BE_SCOLOCK.domain.criteria.dto.CriteriaListResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.UpdateCriteriaItemRequest;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaItemService;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaVersionService;
import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Criteria", description = "제작 기준 관련 API")
@RestController
@RequestMapping("/projects/{projectId}/criteria")
@RequiredArgsConstructor
public class CriteriaController {

    // TODO: 로그인 구현 후 인증된 사용자의 ID로 교체
    private static final Long TEMPORARY_USER_ID = 1L;

    private final CriteriaItemService criteriaItemService;
    private final CriteriaVersionService criteriaVersionService;

    @Operation(summary = "제작 기준 목록 조회",
            description = "내 프로젝트의 최신 버전의 제작기준 항목을 반환합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "제작 기준 목록 조회 성공", useReturnTypeSchema = true,
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "제작 기준 목록"), @ExampleObject(name = "최신 버전에 저장된 항목 없음")})),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "유효하지 않은 프로젝트 ID",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
                    description = "다른 사용자가 소유한 프로젝트",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "프로젝트 또는 제작 기준 버전이 존재하지 않음",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class)))

    })
    @GetMapping
    public ApiResponse<CriteriaListResponse> list(
            @Parameter(description = "제작 기준 목록을 조회할 프로젝트 ID (양의 정수)", example = "1", required = true)
            @PathVariable("projectId") @Positive(message = "프로젝트 ID는 양수여야 합니다.") Long projectId) {
        return ApiResponse.onSuccess(criteriaItemService.getLatestCriteriaItems(projectId, TEMPORARY_USER_ID));
    }

    @PutMapping("/confirm")
    @Operation(summary = "제작 기준 항목 수정")
    public ApiResponse<Void> updateCriteriaItem(@PathVariable("projectId") @Positive Long projectId,
                                                @Valid @RequestBody UpdateCriteriaItemRequest request) {
        criteriaItemService.updateAndConfirmCriteriaItems(projectId, TEMPORARY_USER_ID, request);
        return ApiResponse.onSuccess(null);
    }
}
