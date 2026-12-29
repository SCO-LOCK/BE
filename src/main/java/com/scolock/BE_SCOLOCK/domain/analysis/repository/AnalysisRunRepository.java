package com.scolock.BE_SCOLOCK.domain.analysis.repository;

import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisRun;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisRunRepository extends JpaRepository<RequestAnalysisRun, Long> {
    boolean existsByClientRequestIdAndStatusIn(Long requestId, Collection<AiRunStatus> statuses);

    boolean existsByClientRequestProjectOwnerIdAndStatusIn(Long userId, Collection<AiRunStatus> statuses);

    Optional<RequestAnalysisRun> findByIdAndClientRequestProjectOwnerId(Long analysisId, Long userId);

    List<RunStatus> findByClientRequestProjectIdOrderByCreatedAtDescIdDesc(Long projectId);

    record RunStatus(
            Long clientRequestId,
            Long id,
            AiRunStatus status
    ) {
    }
}
