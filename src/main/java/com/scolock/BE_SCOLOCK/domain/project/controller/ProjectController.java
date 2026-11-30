package com.scolock.BE_SCOLOCK.domain.project.controller;

import com.scolock.BE_SCOLOCK.domain.project.dto.CreateProjectRequest;
import com.scolock.BE_SCOLOCK.domain.project.dto.CreateProjectResponse;
import com.scolock.BE_SCOLOCK.domain.project.dto.ProjectDetailResponse;
import com.scolock.BE_SCOLOCK.domain.project.dto.ProjectListResponse;
import com.scolock.BE_SCOLOCK.domain.project.service.ProjectService;
import com.scolock.BE_SCOLOCK.global.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Project", description = "프로젝트 관련 API")
@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    // TODO: 로그인 구현 후 인증된 사용자의 ID로 교체
    private static final Long TEMPORARY_USER_ID = 1L;

    private final ProjectService projectService;

    @Operation(summary = "프로젝트 생성",
            description = "프로젝트와 첫 번째 제작 기준 버전을 저장합니다. "
                    + "현재는 제작 기준에 대해 텍스트 입력만 지원합니다. "
                    + "로그인 구현 전까지 사용자 ID를 1로 고정합니다. ")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "필드 검증 실패, 제작 기준 텍스트 누락 또는 잘못된 JSON",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "프로젝트명 누락", value = """
                                    {"code":"COMMON400","message":"잘못된 요청입니다.", "data":{"name":"프로젝트 명을 입력해주세요."}}"""),
                            @ExampleObject(name = "제작 기준 텍스트 누락", value = """ 
                                    {"code":"COMMON400","message":"잘못된 요청입니다.","data":null}""")
                    })
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "사용자 ID 1에 해당하는 사용자가 없음", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class),
                    examples = @ExampleObject(value = """
                            {"code":"COMMON404","message":"요청한 리소스를 찾을 수 없습니다.","data":null}
                            """))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "415",
                    description = "지원하지 않는 요청 형식"
            )
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateProjectResponse> create(
            @Valid @RequestBody CreateProjectRequest input) {
        return ApiResponse.onCreated(
                projectService.create(TEMPORARY_USER_ID, input));
    }

    @Operation(summary = "내 프로젝트 목록 조회",
            description = "내 프로젝트별로 분석이 완료된 제작 기준 중 최신 버전의 상태를 반환합니다.")
    @GetMapping
    public ApiResponse<List<ProjectListResponse>> list() {
        return ApiResponse.onSuccess(
                projectService.getMyProjects(TEMPORARY_USER_ID));
    }

    @Operation(summary = "내 프로젝트 세부내용 조회",
            description = "최신 제작 기준이 확정된 내 프로젝트의 프로젝트명과 클라이언트명을 반환합니다.")
    @GetMapping("/{projectId}")
    public ApiResponse<ProjectDetailResponse> getDetail(
            @PathVariable("projectId") @Positive(message = "프로젝트 ID는 양수여야 합니다.") Long projectId) {
        return ApiResponse.onSuccess(
                projectService.getProjectDetail(projectId, TEMPORARY_USER_ID));
    }

}
