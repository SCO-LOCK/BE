package com.scolock.BE_SCOLOCK.domain.criteria.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaFile;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CriteriaFileRepository extends JpaRepository<CriteriaFile, Long> {

    List<CriteriaFile> findByCriteriaVersionIdOrderById(Long versionId);
}
