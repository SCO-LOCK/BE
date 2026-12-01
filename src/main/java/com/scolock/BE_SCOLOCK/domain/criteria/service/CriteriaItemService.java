package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.dto.CriteriaListResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.CriteriaListResponse.ItemResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaItemRepository;
import com.scolock.BE_SCOLOCK.domain.project.service.ProjectService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CriteriaItemService {

    private final ProjectService projectService;
    private final CriteriaVersionService criteriaVersionService;
    private final CriteriaItemRepository criteriaItemRepository;

    public CriteriaListResponse getLatestCriteriaItems(Long projectId, Long userId) {
        projectService.getOwnedProject(projectId, userId);
        CriteriaVersion criteria = criteriaVersionService.getLatestCriteriaVersionByProjectId(projectId);
        List<ItemResponse> items = criteriaItemRepository.findAllByCriteriaVersionIdOrderByItemOrderAsc(
                        criteria.getId())
                .stream()
                .map(ItemResponse::from)
                .toList();
        return new CriteriaListResponse(projectId, criteria.getVersionNo(), criteria.getStatus(), items);
    }
}
