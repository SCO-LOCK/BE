package com.scolock.BE_SCOLOCK.domain.project.dto;

import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "내 프로젝트 목록에 반환할 프로젝트 내용")
public record ProjectListResponse(
        @Schema(description = "프로젝트 ID", example = "1")
        Long projectId,
        @Schema(description = "프로젝트명")
        String name,
        @Schema(description = "프로젝트 클라이언트명")
        String clientName,
        @Schema(description = "프로젝트 제작기준", example = "DRAFT")
        CriteriaVersionStatus criteriaVersionStatus, // 제작기준 확정 상태 반환
        @Schema(description = "프로젝트 생성일")
        LocalDateTime createdAt
) {
    public static ProjectListResponse from(Project project, CriteriaVersionStatus criteriaVersionStatus) {
        return new ProjectListResponse(
                project.getId(),
                project.getName(),
                project.getClientName(),
                criteriaVersionStatus,
                project.getCreatedAt()
        );
    }
}

