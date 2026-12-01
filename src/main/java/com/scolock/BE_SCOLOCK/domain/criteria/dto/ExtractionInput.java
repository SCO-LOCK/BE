package com.scolock.BE_SCOLOCK.domain.criteria.dto;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record ExtractionInput(
        Map<String, String> texts,
        List<ImageSource> images
) {
    public record ImageSource(
            String sourceId,
            String storageKey,
            String mimeType
    ) {
    }

    public Set<String> sourceIds() {
        var ids = new HashSet<>(texts.keySet());
        images.forEach(image -> ids.add(image.sourceId()));
        return ids;
    }
}
