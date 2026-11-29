package com.scolock.BE_SCOLOCK.domain.request.dto;

import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisRunRepository.RunStatus;
import com.scolock.BE_SCOLOCK.domain.request.entity.ClientRequest;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record ClientRequestSummary(
        Long requestId,
        String requestText,
        LocalDateTime createdAt,
        @Schema(description = "가장 최근 AI 분석 ID", nullable = true) Long latestAnalysisId,
        @Schema(description = "가장 최근 AI 분석의 실행 상태", nullable = true) AiRunStatus analysisStatus
) {
    public static ClientRequestSummary from(ClientRequest request, RunStatus latestAnalysis) {
        return new ClientRequestSummary(
                request.getId(),
                request.getRequestText(),
                request.getCreatedAt(),
                latestAnalysis == null ? null : latestAnalysis.id(),
                latestAnalysis == null ? null : latestAnalysis.status()
        );
    }
}
