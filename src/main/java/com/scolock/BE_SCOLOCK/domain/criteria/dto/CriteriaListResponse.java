package com.scolock.BE_SCOLOCK.domain.criteria.dto;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaItem;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record CriteriaListResponse(
        @Schema(description = "프로젝트 ID")
        Long projectId,
        @Schema(description = "프로젝트 제작 기준의 버전", example = "1")
        Integer versionNo,
        @Schema(description = "제작 기준 상태 - 초안/확정", example = "DRAFT")
        CriteriaVersionStatus status,
        @Schema(description = "제작 기준 목록")
        List<ItemResponse> items
) {
    public record ItemResponse(Long id, Integer itemOrder, String title, String content) {
        public static ItemResponse from(CriteriaItem item) {
            return new ItemResponse(item.getId(), item.getItemOrder(), item.getTitle(), item.getContent());
        }
    }
}
