package com.scolock.BE_SCOLOCK.domain.project.repository;

import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    @Query("""
            select p
            from Project p
            where p.owner.id = :userId
              and exists (
                  select r.id
                  from CriteriaExtractionRun r
                  where r.criteriaVersion.project = p
                    and r.status = :status
              )
            order by p.createdAt desc, p.id desc
            """)
    List<Project> findAllByOwnerAndExtractionStatus(
            @Param("userId") Long userId,
            @Param("status") AiRunStatus status);

}
