package com.scolock.BE_SCOLOCK.domain.analysis.entity;

import com.scolock.BE_SCOLOCK.domain.analysis.enums.RequestAnalysisClassification;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "request_analysis_items", uniqueConstraints = {
        @UniqueConstraint(name = "uk_request_analysis_items_order", columnNames = {"request_analysis_run_id", "item_order"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RequestAnalysisItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_analysis_run_id", nullable = false)
    private RequestAnalysisRun analysisRun;

    @Column(name = "item_order", nullable = false)
    private Integer itemOrder;

    @Column(name = "title", nullable = false, columnDefinition = "text")
    private String title;

    @Column(name = "request_excerpt", columnDefinition = "text")
    private String requestExcerpt;

    @Enumerated(EnumType.STRING)
    @Column(name = "classification", nullable = false)
    private RequestAnalysisClassification classification;

    @Column(name = "reason", nullable = false, columnDefinition = "text")
    private String reason;

    @Column(name = "criteria_evidence", columnDefinition = "text")
    private String criteriaEvidence;

    @Column(name = "suggested_question", nullable = false, columnDefinition = "text")
    private String suggestedQuestion;

    @Builder
    public RequestAnalysisItem(
            RequestAnalysisRun analysisRun,
            Integer itemOrder,
            String title,
            String requestExcerpt,
            RequestAnalysisClassification classification,
            String reason,
            String criteriaEvidence,
            String suggestedQuestion
    ) {
        this.analysisRun = analysisRun;
        this.itemOrder = itemOrder;
        this.title = title;
        this.requestExcerpt = requestExcerpt;
        this.classification = classification;
        this.reason = reason;
        this.criteriaEvidence = criteriaEvidence;
        this.suggestedQuestion = suggestedQuestion;
    }
}
