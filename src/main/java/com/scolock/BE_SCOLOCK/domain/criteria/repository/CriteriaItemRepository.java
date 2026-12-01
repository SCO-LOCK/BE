package com.scolock.BE_SCOLOCK.domain.criteria.repository;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CriteriaItemRepository extends JpaRepository<CriteriaItem, Long> {
    List<CriteriaItem> findAllByCriteriaVersionIdOrderByItemOrderAsc(Long criteriaVersionId);
}
