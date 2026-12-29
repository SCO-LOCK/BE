package com.scolock.BE_SCOLOCK.domain.request.controller;

import com.scolock.BE_SCOLOCK.domain.request.dto.ClientRequestListResponse;
import com.scolock.BE_SCOLOCK.domain.request.dto.ClientRequestResponse;
import com.scolock.BE_SCOLOCK.domain.request.dto.CreateClientRequestRequest;
import com.scolock.BE_SCOLOCK.domain.request.service.ClientRequestService;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Client Requests", description = "프로젝트별 클라이언트 요청 사항 API")
@RestController
@RequestMapping("/projects/{projectId}/requests")
@RequiredArgsConstructor
public class ClientRequestController {

    private final ClientRequestService clientRequestService;

    @Operation(summary = "클라이언트 요청 사항 등록",
            description = "Bearer 액세스 토큰이 필요합니다. "
                    + "로그인한 회원이 소유한 프로젝트에 요청 사항을 등록합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201",
                    description = "요청 사항 등록 성공", useReturnTypeSchema = true,
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = """
                            {"code":"COMMON201","message":"생성이 완료되었습니다.","data":{"createdAt":"2026-11-14T15:00:00Z","requestText":"버튼 색상을 변경해 주세요.","projectId":1,"id":1}}
                            """))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "요청 내용 누락/빈 문자열/공백, 잘못된 JSON 또는 유효하지 않은 프로젝트 ID",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class),
                            examples = {
                                    @ExampleObject(name = "필드 검증 실패", value = """
                                            {"code":"COMMON400","message":"잘못된 요청입니다.",
                                             "data":{"requestText":"요청 사항 내용을 입력해 주세요."}}
                                            """),
                                    @ExampleObject(name = "잘못된 JSON 또는 ID 형식", value = """
                                            {"code":"COMMON400","message":"잘못된 요청입니다.","data":null}
                                            """)
                            })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
                    description = "액세스 토큰이 없거나 유효하지 않음",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class),
                            examples = @ExampleObject(value = """
                                    {"code":"COMMON401","message":"인증이 필요합니다.","data":null}
                                    """))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "본인이 소유한 프로젝트를 찾을 수 없음",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class),
                            examples = @ExampleObject(value = """
                                    {"code":"PROJECT404","message":"프로젝트를 찾을 수 없습니다.","data":null}
                                    """))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500",
                    description = "서버 내부 오류",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class),
                            examples = @ExampleObject(value = """
                                    {"code":"COMMON500","message":"서버 내부 오류가 발생했습니다.","data":null}
                                    """)))
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ClientRequestResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "요청 사항을 등록할 프로젝트 ID (양의 정수)", example = "1", required = true)
            @PathVariable @Positive(message = "프로젝트 ID는 양수여야 합니다.") Long projectId,
            @Valid @RequestBody CreateClientRequestRequest input) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ApiResponse.onCreated(clientRequestService.create(projectId, userId, input));
    }

    @Operation(summary = "클라이언트 요청 목록 조회",
            description = "프로젝트의 요청 사항을 최신 등록순으로 조회합니다. 분석 이력이 없으면 분석 ID와 상태는 null입니다.")
    @GetMapping
    public ApiResponse<ClientRequestListResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @Positive(message = "프로젝트 ID는 양수여야 합니다.") Long projectId) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ApiResponse.onSuccess(clientRequestService.list(projectId, userId));
    }
}
