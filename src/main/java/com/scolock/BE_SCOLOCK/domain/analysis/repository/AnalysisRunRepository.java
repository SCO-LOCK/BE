package com.scolock.BE_SCOLOCK.domain.analysis.repository;

import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisRun;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisRunRepository extends JpaRepository<RequestAnalysisRun, Long> {
    boolean existsByClientRequestIdAndStatusIn(Long requestId, Collection<AiRunStatus> statuses);

    boolean existsByClientRequestProjectGuestOwnerIdAndStatusIn(Long guestUserId, Collection<AiRunStatus> statuses);

    List<RunStatus> findByClientRequestProjectIdOrderByCreatedAtDescIdDesc(Long projectId);

    record RunStatus(
            Long clientRequestId,
            Long id,
            AiRunStatus status
    ) {
    }
}
