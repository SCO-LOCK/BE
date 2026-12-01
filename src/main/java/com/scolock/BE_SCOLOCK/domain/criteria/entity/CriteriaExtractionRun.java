package com.scolock.BE_SCOLOCK.domain.criteria.entity;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "criteria_extraction_runs", indexes = {
        @Index(name = "idx_extraction_version_created", columnList = "criteria_version_id, created_at"),
        @Index(name = "idx_extraction_status_created", columnList = "status, created_at")
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CriteriaExtractionRun extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criteria_version_id", nullable = false)
    private CriteriaVersion criteriaVersion;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'PENDING'")
    @Column(name = "status", nullable = false)
    private AiRunStatus status = AiRunStatus.PENDING;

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

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "attempt_number")
    private Integer attemptNumber;

    public CriteriaExtractionRun(CriteriaVersion version, String model, String prompt, String key, int attempt) {
        criteriaVersion = version;
        modelName = model;
        promptVersion = prompt;
        idempotencyKey = key;
        attemptNumber = attempt;
    }

    public void startProcessing() {
        status = AiRunStatus.PROCESSING;
        startedAt = LocalDateTime.now();
    }

    public void recordCall() {
        llmCalledAt = LocalDateTime.now();
    }

    public void complete(String result) {
        resultJson = result;
        status = AiRunStatus.COMPLETED;
        finishedAt = LocalDateTime.now();
    }

    public void fail(String code, String message) {
        status = AiRunStatus.FAILED;
        errorCode = code;
        errorMessage = message;
        finishedAt = LocalDateTime.now();
    }
}
