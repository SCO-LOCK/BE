package com.scolock.BE_SCOLOCK.domain.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProjectDetailResponse(
        @Schema(description = "프로젝트 명", example = "프로젝트이름")
        String projectName,
        @Schema(description = "프로젝트 클라이언트명")
        String clientName
) {
}
