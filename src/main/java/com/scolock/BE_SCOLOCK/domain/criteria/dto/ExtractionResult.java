package com.scolock.BE_SCOLOCK.domain.criteria.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ExtractionResult(
        @JsonProperty("baseline_candidates") List<Candidate> candidates
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Candidate(
            String title,
            String content,
            @JsonProperty("source_ids") List<String> sourceIds
    ) {
    }
}
