package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.analysis.ai.AnalysisAiException;
import com.scolock.BE_SCOLOCK.domain.criteria.ai.CriteriaExtractionClient;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionInput;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionResult;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ExtractionWorker {
    private final ExtractionPersistenceService persistence;
    private final CriteriaExtractionClient client;

    @Async("analysisExecutor")
    public void extract(Long id, ExtractionInput input) {
        ExtractionResult result;
        try {
            persistence.start(id);
            var prompt = client.prepare(input);
            persistence.recordCall(id);
            result = client.extract(prompt, input.sourceIds());
        } catch (AnalysisAiException e) {
            persistence.fail(id, e.getCode(), e.getMessage());
            return;
        } catch (RuntimeException e) {
            persistence.fail(id, "EXTRACTION_FAILED", "제작 자료를 처리하지 못했습니다.");
            return;
        }
        try {
            persistence.complete(id, result);
        } catch (RuntimeException e) {
            persistence.fail(id, "SAVE_FAILED", "제작 기준 후보를 저장하지 못했습니다.");
        }
    }
}
