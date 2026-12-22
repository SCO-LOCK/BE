package com.scolock.BE_SCOLOCK.domain.project.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    @Query("""
            select v
            from CriteriaVersion v
            join fetch v.project p
            where p.guestOwner.id = :guestUserId
              and v.versionNo = (
                  select max(completed.versionNo)
                  from CriteriaExtractionRun r
                  join r.criteriaVersion completed
                  where completed.project = p and r.status = :status
              )
            order by p.createdAt desc, p.id desc
            """)
    List<CriteriaVersion> findLatestCriteriaVersionsByOwnerAndExtractionStatus(
            @Param("guestUserId") Long guestUserId,
            @Param("status") AiRunStatus status);
}
