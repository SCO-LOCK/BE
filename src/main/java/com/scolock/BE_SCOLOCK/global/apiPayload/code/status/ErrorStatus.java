package com.scolock.BE_SCOLOCK.global.apiPayload.code.status;

import com.scolock.BE_SCOLOCK.global.apiPayload.code.BaseErrorCode;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.ErrorReasonDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ErrorStatus implements BaseErrorCode {

    // COMMON
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON400", "잘못된 요청입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "COMMON401", "인증이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "COMMON403", "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON404", "요청한 리소스를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "COMMON405", "지원하지 않는 HTTP 메서드입니다."),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "COMMON406", "요청한 응답 형식을 제공할 수 없습니다."),
    CONTENT_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "COMMON413", "요청 데이터가 너무 큽니다."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "COMMON415", "지원하지 않는 요청 형식입니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON500", "서버 내부 오류가 발생했습니다."),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "COMMON503", "서비스를 일시적으로 이용할 수 없습니다."),

    // PROJECT
    PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "PROJECT404", "프로젝트를 찾을 수 없습니다."),

    // REQUEST
    CLIENT_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "REQUEST404", "요청 사항을 찾을 수 없습니다."),

    CONCURRENT_TASK(HttpStatus.CONFLICT, "CONCURRENT_TASK", "진행 중인 AI 작업이 있습니다."),
    RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", "24시간 추출 호출 한도에 도달했습니다."),
    RETRY_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "RETRY_LOCKED", "실패 재시도 횟수를 소진했습니다. 24시간 후 다시 시도해 주세요."),
    OPERATION_NOT_ALLOWED(HttpStatus.CONFLICT, "OPERATION_NOT_ALLOWED", "이미 추출 또는 확정된 제작 기준입니다."),
    PROCESSING_BUDGET_EXCEEDED(HttpStatus.CONTENT_TOO_LARGE, "PROCESSING_BUDGET_EXCEEDED", "AI 입력 처리 예산을 초과했습니다."),

    // CRITERIA
    EXTRACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "EXTRACTION404", "제작 기준 추출 실행을 찾을 수 없습니다."),
    UNSUPPORTED_FILE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE", "지원하지 않는 파일 형식 또는 구조입니다."),
    FILE_PARSE_FAILED(HttpStatus.BAD_REQUEST, "FILE_PARSE_FAILED", "첨부파일의 내용을 읽을 수 없습니다."),
    CRITERIA_VERSION_NOT_FOUND(HttpStatus.NOT_FOUND, "CRITERIA404", "제작 기준 버전을 찾을 수 없습니다."),
    CRITERIA_VERSION_NOT_CONFIRMED(HttpStatus.CONFLICT, "CRITERIA409", "제작 기준이 확정되지 않았습니다."),
    CRITERIA_VERSION_NOT_DRAFT(HttpStatus.CONFLICT, "CRITERIA409_NOT_DRAFT", "초안 상태의 제작 기준만 수정할 수 있습니다."),

    // ANALYSIS
    ANALYSIS_NOT_FOUND(HttpStatus.NOT_FOUND, "ANALYSIS404", "분석을 찾을 수 없습니다."),
    ANALYSIS_IN_PROGRESS(HttpStatus.CONFLICT, "ANALYSIS409", "이미 분석 중인 요청입니다."),
    ANALYSIS_ALREADY_COMPLETED(HttpStatus.CONFLICT, "ANALYSIS409_COMPLETED", "이미 분석이 완료된 요청입니다."),

    // AUTH
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "AUTH403_1", "이메일 인증이 완료된 계정만 가입할 수 있습니다."),
    SIGNUP_SESSION_EXPIRED(HttpStatus.UNAUTHORIZED, "AUTH401_1", "회원가입 세션이 만료되었습니다. 다시 로그인해주세요."),
    REQUIRED_AGREEMENT_MISSING(HttpStatus.BAD_REQUEST, "AUTH400_1", "필수 약관에 동의해주세요."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401_2", "유효하지 않거나 만료된 Refresh Token입니다."),
    AUTH_SESSION_CONFLICT(HttpStatus.CONFLICT, "AUTH409_1", "로그인 세션이 변경되었습니다. 다시 시도해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    @Override
    public ErrorReasonDTO getReason() {
        return ErrorReasonDTO.builder()
                .message(message)
                .code(code)
                .build();
    }

    @Override
    public ErrorReasonDTO getReasonHttpStatus() {
        return ErrorReasonDTO.builder()
                .message(message)
                .code(code)
                .httpStatus(httpStatus)
                .build();
    }
}
