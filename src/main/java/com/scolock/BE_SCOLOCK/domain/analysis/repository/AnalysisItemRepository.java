package com.scolock.BE_SCOLOCK.domain.analysis.repository;

import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisItemRepository extends JpaRepository<RequestAnalysisItem, Long> {
    List<RequestAnalysisItem> findAllByAnalysisRunIdOrderByItemOrderAsc(Long analysisRunId);
}
