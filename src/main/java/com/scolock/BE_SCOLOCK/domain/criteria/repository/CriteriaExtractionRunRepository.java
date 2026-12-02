package com.scolock.BE_SCOLOCK.domain.criteria.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaExtractionRun;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CriteriaExtractionRunRepository extends JpaRepository<CriteriaExtractionRun, Long> {
    interface RunStatusView {
        Long getCriteriaVersionId();
        AiRunStatus getStatus();
        String getErrorCode();
        String getErrorMessage();
    }

    @Query("""
            select v.id as criteriaVersionId, r.status as status,
                   r.errorCode as errorCode, r.errorMessage as errorMessage
            from CriteriaExtractionRun r
            join r.criteriaVersion v
            join v.project p
            where r.id = :runId and p.id = :projectId and p.owner.id = :userId
            """)
    Optional<RunStatusView> findOwnedRunStatus(@Param("runId") Long runId, @Param("projectId") Long projectId,
                                               @Param("userId") Long userId);

    Optional<CriteriaExtractionRun> findByCriteriaVersionIdAndIdempotencyKey(Long versionId, String key);
    Optional<CriteriaExtractionRun> findFirstByCriteriaVersionIdOrderByIdDesc(Long versionId);
    boolean existsByCriteriaVersionProjectOwnerIdAndStatusIn(Long ownerId, Collection<AiRunStatus> statuses);
    long countByCriteriaVersionProjectOwnerIdAndLlmCalledAtAfter(Long ownerId, LocalDateTime since);
}
