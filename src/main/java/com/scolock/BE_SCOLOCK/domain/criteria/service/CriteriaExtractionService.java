package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.ai.CriteriaExtractionClient;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionResponse;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaExtractionRunRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaItemRepository;
import com.scolock.BE_SCOLOCK.domain.project.service.ProjectService;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CriteriaExtractionService {
    private final ExtractionPersistenceService extractionPersistenceService;
    private final ExtractionWorker worker;
    private final CriteriaExtractionClient client;
    private final ProjectService projectService;
    private final CriteriaExtractionRunRepository criteriaExtractionRunRepository;
    private final CriteriaItemRepository criteriaItemRepository;

    @Transactional(readOnly = true)
    public ExtractionResponse getExtraction(Long projectId, Long extractionRunId, Long guestUserId) {
        var run = criteriaExtractionRunRepository.findOwnedRunStatus(extractionRunId, projectId, guestUserId)
                .orElseThrow(() -> {
                    projectService.getOwnedProject(projectId, guestUserId);
                    return new GeneralException(ErrorStatus.EXTRACTION_NOT_FOUND);
                });
        List<ExtractionResponse.Item> candidates = run.getStatus() == AiRunStatus.COMPLETED
                ? criteriaItemRepository.findAllByCriteriaVersionIdOrderByItemOrderAsc(run.getCriteriaVersionId())
                .stream()
                .map(ExtractionResponse.Item::from)
                .toList()
                : List.of();
        return new ExtractionResponse(extractionRunId, run.getStatus(), candidates, run.getErrorCode(),
                run.getErrorMessage());
    }

    public Long create(Long projectId, Long guestUserId, String key) {
        var submission = extractionPersistenceService.submit(projectId, guestUserId, key, client.getModel());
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
