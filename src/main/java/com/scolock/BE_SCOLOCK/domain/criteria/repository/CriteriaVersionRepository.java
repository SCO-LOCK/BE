package com.scolock.BE_SCOLOCK.domain.criteria.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface CriteriaVersionRepository extends JpaRepository<CriteriaVersion, Long> {
    // 프로젝트 상세 조회(CONFIRMED인지 확인)
    Optional<CriteriaVersion> findFirstByProjectIdOrderByVersionNoDesc(Long projectId);

    // 제작 기준 상태(DRAFT) 확인하고 수정하기 위해
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CriteriaVersion> findTopByProjectIdOrderByVersionNoDesc(Long projectId);
}
