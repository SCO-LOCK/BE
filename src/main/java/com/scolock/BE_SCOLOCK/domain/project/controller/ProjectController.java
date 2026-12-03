package com.scolock.BE_SCOLOCK.domain.project.controller;

import com.scolock.BE_SCOLOCK.domain.guest.service.GuestSessionService;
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
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Project", description = "프로젝트 관련 API")
@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;
    private final GuestSessionService guestSessionService;

    @Operation(summary = "프로젝트 생성",
            description = "프로젝트와 첫 번째 제작 기준 버전을 저장합니다. "
                    + "criteriaText와 file 중 하나 이상을 전달합니다. 여러 파일은 file 필드를 반복합니다. "
                    + "유효한 게스트 세션이 필요합니다. ")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "필드 검증 실패, 제작 기준 누락 또는 첨부파일 파싱 실패",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "프로젝트명 누락", value = """
                                    {"code":"COMMON400","message":"잘못된 요청입니다.", "data":{"name":"프로젝트 명을 입력해주세요."}}"""),
                            @ExampleObject(name = "제작 기준 누락", value = """
                                    {"code":"COMMON400","message":"잘못된 요청입니다.","data":null}""")
                    })
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "유효한 게스트 세션이 없음", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class),
                    examples = @ExampleObject(value = """
                            {"code":"COMMON401","message":"인증이 필요합니다.","data":null}
                            """))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "415",
                    description = "지원하지 않는 요청 형식, 첨부파일 형식 또는 PDF 구조"
            )
    })
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateProjectResponse> create(HttpServletRequest request,
                                                     @Valid @ModelAttribute CreateProjectRequest input) {
        Long guestUserId = guestSessionService.requireGuestId(request);
        return ApiResponse.onCreated(projectService.create(guestUserId, input));
    }

    @Operation(summary = "내 프로젝트 목록 조회",
            description = "내 프로젝트별로 분석이 완료된 제작 기준 중 최신 버전의 상태를 반환합니다.")
    @GetMapping
    public ApiResponse<ProjectListResponse> list(HttpServletRequest request) {
        Long guestUserId = guestSessionService.requireGuestId(request);
        return ApiResponse.onSuccess(
                new ProjectListResponse(projectService.getMyProjects(guestUserId)));
    }

    @Operation(summary = "내 프로젝트 세부내용 조회",
            description = "최신 제작 기준이 확정된 내 프로젝트의 프로젝트명과 클라이언트명을 반환합니다.")
    @GetMapping("/{projectId}")
    public ApiResponse<ProjectDetailResponse> getDetail(
            HttpServletRequest request,
            @PathVariable("projectId") @Positive(message = "프로젝트 ID는 양수여야 합니다.")
            Long projectId) {
        Long guestUserId = guestSessionService.requireGuestId(request);
        return ApiResponse.onSuccess(
                projectService.getProjectDetail(projectId, guestUserId));
    }

}
