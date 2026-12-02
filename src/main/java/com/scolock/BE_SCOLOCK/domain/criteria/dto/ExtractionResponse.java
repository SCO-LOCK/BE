package com.scolock.BE_SCOLOCK.domain.criteria.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaItem;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ExtractionResponse(
        Long extractionRunId,
        AiRunStatus status,
        @Schema(description = "표시 순서로 정렬된 검토용 제작 기준 후보. 완료 전이나 실패 시 빈 배열입니다.")
        List<Item> items,
        @Schema(description = "실패 시 오류 코드")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String errorCode,
        @Schema(description = "실패 시 사용자에게 표시할 메시지")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String message
) {
    public record Item(
            Long id,
            Integer itemOrder,
            String title,
            String content
    ) {
        public static Item from(CriteriaItem item) {
            return new Item(
                    item.getId(),
                    item.getItemOrder(),
                    item.getTitle(),
                    item.getContent()
            );
        }
    }
}
