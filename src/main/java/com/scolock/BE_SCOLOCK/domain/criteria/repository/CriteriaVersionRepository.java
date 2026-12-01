package com.scolock.BE_SCOLOCK.domain.criteria.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface CriteriaVersionRepository extends JpaRepository<CriteriaVersion, Long> {
    Optional<CriteriaVersion> findFirstByProjectIdOrderByVersionNoDesc(Long projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CriteriaVersion> findByIdAndProject_Id(Long id, Long projectId);
}
