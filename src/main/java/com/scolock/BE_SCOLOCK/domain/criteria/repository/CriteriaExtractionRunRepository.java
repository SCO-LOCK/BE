package com.scolock.BE_SCOLOCK.domain.criteria.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaExtractionRun;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CriteriaExtractionRunRepository extends JpaRepository<CriteriaExtractionRun, Long> {
    Optional<CriteriaExtractionRun> findByIdAndCriteriaVersionProjectId(Long id, Long projectId);
    Optional<CriteriaExtractionRun> findByCriteriaVersionIdAndIdempotencyKey(Long versionId, String key);
    Optional<CriteriaExtractionRun> findFirstByCriteriaVersionIdOrderByIdDesc(Long versionId);
    boolean existsByCriteriaVersionProjectOwnerIdAndStatusIn(Long ownerId, Collection<AiRunStatus> statuses);
    long countByCriteriaVersionProjectOwnerIdAndLlmCalledAtAfter(Long ownerId, LocalDateTime since);
}
