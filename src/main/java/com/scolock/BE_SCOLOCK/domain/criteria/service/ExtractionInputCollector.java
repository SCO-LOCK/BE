package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionInput;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionInput.ImageSource;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.ExtractionStatus;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaFileRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
class ExtractionInputCollector {
    private final CriteriaFileRepository files;

    // UTF-8 byte count bounds the text token count conservatively without truncating any source.
    @Value("${app.criteria.max-text-bytes:48000}")
    private int maxTextBytes;
    @Value("${app.criteria.max-images:4}")
    private int maxImages;

    ExtractionInput collect(CriteriaVersion version) {
        var texts = new LinkedHashMap<String, String>();
        var images = new ArrayList<ImageSource>();
        if (StringUtils.hasText(version.getSourceText())) {
            texts.put("source-text", version.getSourceText());
        }
        for (var file : files.findByCriteriaVersionIdOrderById(version.getId())) {
            String id = "source-file-" + file.getId();
            if (file.getDeleteRequestedAt() != null) {
                throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
            }
            switch (file.getMimeType()) {
                case "text/plain", "text/markdown", "application/pdf" -> {
                    if (file.getTextExtractionStatus() != ExtractionStatus.COMPLETED
                            || !StringUtils.hasText(file.getExtractedText())) {
                        throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
                    }
                    texts.put(id, file.getExtractedText());
                }
                case "image/jpeg", "image/png" -> {
                    if (file.getTextExtractionStatus() != ExtractionStatus.NOT_APPLICABLE) {
                        throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
                    }
                    images.add(new ImageSource(id, file.getStorageKey(), file.getMimeType()));
                }
                default -> throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
            }
        }
        if (texts.isEmpty() && images.isEmpty()) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        long bytes = texts.values().stream().mapToLong(t -> t.getBytes(StandardCharsets.UTF_8).length).sum();
        if (bytes > maxTextBytes || images.size() > maxImages) {
            throw new GeneralException(ErrorStatus.PROCESSING_BUDGET_EXCEEDED);
        }
        return new ExtractionInput(texts, images);
    }
}
