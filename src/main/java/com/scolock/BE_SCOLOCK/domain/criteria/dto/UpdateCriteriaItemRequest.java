package com.scolock.BE_SCOLOCK.domain.criteria.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "제작 기준 항목 일괄 수정 요청")
public record UpdateCriteriaItemRequest(
        @Schema(description = "제작기준버전 ID", example = "1")
        @NotNull @Positive Long criteriaId,
        @Schema(description = "수정할 제작 기준 항목 목록")
        @NotEmpty(message = "제작 기준 항목은 하나 이상 필요합니다.")
        List<@NotNull @Valid Item> items

) {
    @Schema(description = "제작 기준 항목 수정 정보")
    public record Item(
            @Schema(description = "제작 기준 항목 ID", example = "10")
            @NotNull(message = "제작 기준 항목 ID는 필수입니다.") @Positive
            Long id,
            @Schema(description = "제작 기준 제목", example = "영상 길이")
            @NotBlank(message = "제목은 필수입니다.") @Size(max = 30, message = "제목은 30자 이하여야 합니다.")
            String title,
            @Schema(description = "제작 기준 내용", example = "영상은 30초로 제작합니다.")
            @NotBlank(message = "내용은 필수입니다.")
            String content
    ) {
    }
}
