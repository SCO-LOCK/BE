package com.scolock.BE_SCOLOCK.domain.analysis.entity;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.request.entity.ClientRequest;
import com.scolock.BE_SCOLOCK.global.entity.BaseEntity;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "request_analysis_runs", indexes = {
        @Index(name = "idx_request_analysis_request_created", columnList = "client_request_id, created_at"),
        @Index(name = "idx_request_analysis_criteria", columnList = "criteria_version_id"),
        @Index(name = "idx_request_analysis_status_created", columnList = "status, created_at")
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RequestAnalysisRun extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_request_id", nullable = false)
    private ClientRequest clientRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criteria_version_id", nullable = false)
    private CriteriaVersion criteriaVersion;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'PENDING'")
    @Column(name = "status", nullable = false)
    private AiRunStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_json", columnDefinition = "json")
    private String resultJson;

    @Column(name = "model_name", length = 100)
    private String modelName;

    @Column(name = "prompt_version", length = 40)
    private String promptVersion;

    @Column(name = "error_code", length = 60)
    private String errorCode;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "llm_called_at")
    private LocalDateTime llmCalledAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    public void startProcessing() {
        this.status = AiRunStatus.PROCESSING;
        this.startedAt = LocalDateTime.now();
    }

    public void complete(String resultJson, String modelName) {
        this.resultJson = resultJson;
        this.modelName = modelName;
        this.status = AiRunStatus.COMPLETED;
        this.finishedAt = LocalDateTime.now();
    }

    public void fail(String code, String message) {
        this.status = AiRunStatus.FAILED;
        this.errorCode = code;
        this.errorMessage = message;
        this.finishedAt = LocalDateTime.now();
    }

    @Builder
    public RequestAnalysisRun(
            ClientRequest clientRequest,
            CriteriaVersion criteriaVersion,
            AiRunStatus status,
            String resultJson,
            String modelName,
            String promptVersion,
            String errorCode,
            String errorMessage,
            LocalDateTime startedAt,
            LocalDateTime finishedAt
    ) {
        this.clientRequest = clientRequest;
        this.criteriaVersion = criteriaVersion;
        this.status = status == null ? AiRunStatus.PENDING : status;
        this.resultJson = resultJson;
        this.modelName = modelName;
        this.promptVersion = promptVersion;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }
}
