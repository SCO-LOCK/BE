package com.scolock.BE_SCOLOCK.domain.project.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    // 회원이 소유한 프로젝트 조회
    Optional<Project> findByIdAndOwnerId(Long id, Long ownerId);

    // 회원별 최신 제작 기준 추출 완료 프로젝트 목록 조회
    @Query("""
            select v
            from CriteriaVersion v
            join fetch v.project p
            where p.owner.id = :userId
              and v.versionNo = (
                  select max(completed.versionNo)
                  from CriteriaExtractionRun r
                  join r.criteriaVersion completed
                  where completed.project = p
                    and r.status = :status
              )
            order by p.createdAt desc, p.id desc
            """)
    List<CriteriaVersion> findLatestCriteriaVersionsByOwnerAndExtractionStatus(
            @Param("userId") Long userId,
            @Param("status") AiRunStatus status
    );
}