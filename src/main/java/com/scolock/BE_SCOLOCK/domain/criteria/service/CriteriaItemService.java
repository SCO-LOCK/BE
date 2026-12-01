package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.dto.CriteriaListResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.CriteriaListResponse.ItemResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.UpdateCriteriaItemRequest;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaItem;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaItemRepository;
import com.scolock.BE_SCOLOCK.domain.project.service.ProjectService;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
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

    @Transactional
    public void updateAndConfirmCriteriaItems(Long projectId, Long userId, UpdateCriteriaItemRequest request) {
        projectService.getOwnedProject(projectId, userId);
        CriteriaVersion version = criteriaVersionService.getDraftCriteriaVersionForUpdate(projectId,
                request.criteriaId());
        if (!projectId.equals(version.getProject().getId())) {
            throw new GeneralException(ErrorStatus.CRITERIA_VERSION_NOT_FOUND);
        }

        Map<Long, CriteriaItem> itemsById = criteriaItemRepository
                .findAllByCriteriaVersionIdOrderByItemOrderAsc(version.getId())
                .stream()
                .collect(Collectors.toMap(CriteriaItem::getId, Function.identity()));

        Set<Long> requestedIds = new HashSet<>();
        for (UpdateCriteriaItemRequest.Item input : request.items()) {
            if (!requestedIds.add(input.id())) {
                throw new GeneralException(ErrorStatus.BAD_REQUEST);
            }
        }
        if (!itemsById.keySet().containsAll(requestedIds)) {
            throw new GeneralException(ErrorStatus.NOT_FOUND);
        }
        if (!requestedIds.containsAll(itemsById.keySet())) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        for (UpdateCriteriaItemRequest.Item input : request.items()) {
            itemsById.get(input.id()).update(input.title(), input.content());
        }
        version.confirm(LocalDateTime.now());
    }
}
