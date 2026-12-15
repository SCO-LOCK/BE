package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.ai.CriteriaExtractionClient;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionInput;
import com.scolock.BE_SCOLOCK.domain.criteria.dto.ExtractionResult;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaExtractionRun;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaItem;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaExtractionRunRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaItemRepository;
import com.scolock.BE_SCOLOCK.domain.project.service.ProjectService;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
@Transactional
public class ExtractionPersistenceService {
    private final AiTaskGuard taskGuard;
    private final ProjectService projects;
    private final CriteriaVersionService versions;
    private final CriteriaExtractionRunRepository runs;
    private final CriteriaItemRepository items;
    private final ExtractionInputCollector inputs;
    private final JsonMapper mapper;

    record Submission(Long id, ExtractionInput input) {
    }

    public Submission submit(Long projectId, Long guestUserId, String key, String model) {
        taskGuard.lockOwner(guestUserId);
        projects.getOwnedProject(projectId, guestUserId);
        var version = versions.getLatestCriteriaVersionByProjectId(projectId);
        if (key != null) {
            var previous = runs.findByCriteriaVersionIdAndIdempotencyKey(version.getId(), key);
            if (previous.isPresent()) {
                return new Submission(previous.get().getId(), null);
            }
        }
        var latest = runs.findFirstByCriteriaVersionIdOrderByIdDesc(version.getId());
        if (version.getStatus() == CriteriaVersionStatus.CONFIRMED
                || latest.filter(run -> run.getStatus() == AiRunStatus.COMPLETED).isPresent()) {
            throw new GeneralException(ErrorStatus.OPERATION_NOT_ALLOWED);
        }
        taskGuard.requireIdle(guestUserId);
        var since = Instant.now().minus(Duration.ofHours(24));
        int attempt = 1;
        if (latest.isPresent()) {
            var last = latest.get();
            int previousAttempt = last.getAttemptNumber() == null ? 1 : last.getAttemptNumber();
            if (previousAttempt >= 3 && last.getFinishedAt().isAfter(since)) {
                throw new GeneralException(ErrorStatus.RETRY_LOCKED);
            }
            if (previousAttempt < 3) {
                attempt = previousAttempt + 1;
            }
        }
        if (runs.countByCriteriaVersionProjectGuestOwnerIdAndLlmCalledAtAfter(guestUserId, since) >= 10) {
            throw new GeneralException(ErrorStatus.RATE_LIMIT_EXCEEDED);
        }
        var input = inputs.collect(version);
        var run = runs.save(new CriteriaExtractionRun(version, model, CriteriaExtractionClient.PROMPT_VERSION,
                key, attempt));
        return new Submission(run.getId(), input);
    }

    public void start(Long id) {
        runs.getReferenceById(id).startProcessing();
    }

    public void recordCall(Long id) {
        runs.getReferenceById(id).recordCall();
    }

    public void complete(Long id, ExtractionResult result) {
        var run = runs.getReferenceById(id);
        var version = run.getCriteriaVersion();
        int order = 1;
        for (var card : result.candidates()) {
            String sources = card.sourceIds() == null ? null : mapper.writeValueAsString(card.sourceIds());
            items.save(new CriteriaItem(version, order++, card.title(), card.content(), sources));
        }
        run.complete(mapper.writeValueAsString(result));
    }

    public void fail(Long id, String code, String message) {
        runs.getReferenceById(id).fail(code, message);
    }
}
