package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.ai.CriteriaExtractionClient;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CriteriaExtractionService {
    private final ExtractionPersistenceService extractionPersistenceService;
    private final ExtractionWorker worker;
    private final CriteriaExtractionClient client;

    public Long create(Long projectId, Long userId, String key) {
        var submission = extractionPersistenceService.submit(projectId, userId, key, client.getModel());
        if (submission.input() != null) {
            try {
                worker.extract(submission.id(), submission.input());
            } catch (TaskRejectedException e) {
                extractionPersistenceService.fail(submission.id(), "EXTRACTION_UNAVAILABLE", "추출 작업을 시작하지 못했습니다.");
                throw new GeneralException(ErrorStatus.SERVICE_UNAVAILABLE);
            }
        }
        return submission.id();
    }
}
