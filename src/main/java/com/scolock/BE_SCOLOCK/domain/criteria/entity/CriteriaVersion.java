package com.scolock.BE_SCOLOCK.domain.criteria.entity;

import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.global.entity.BaseEntity;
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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

@Getter
@Entity
@Table(name = "criteria_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_criteria_project_version", columnNames = {"project_id", "version_no"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CriteriaVersion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "version_no", nullable = false)
    private Integer versionNo;

    @Column(name = "source_text", length = 2000)
    private String sourceText;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'DRAFT'")
    @Column(nullable = false)
    private CriteriaVersionStatus status = CriteriaVersionStatus.DRAFT;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Builder
    public CriteriaVersion(
            Project project,
            Integer versionNo,
            String sourceText
    ) {
        this.project = project;
        this.versionNo = versionNo;
        this.sourceText = sourceText;
    }

    public void confirm(LocalDateTime confirmedAt) {
        this.status = CriteriaVersionStatus.CONFIRMED;
        this.confirmedAt = confirmedAt;
    }
}
