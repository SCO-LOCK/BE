package com.scolock.BE_SCOLOCK.domain.analysis.service;

import com.scolock.BE_SCOLOCK.domain.analysis.ai.RequestAnalysisClient;
import com.scolock.BE_SCOLOCK.domain.analysis.dto.AnalysisResult;
import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisItem;
import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisRun;
import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisItemRepository;
import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisRunRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaItemRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.service.AiTaskGuard;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaVersionService;
import com.scolock.BE_SCOLOCK.domain.project.service.ProjectService;
import com.scolock.BE_SCOLOCK.domain.request.entity.ClientRequest;
import com.scolock.BE_SCOLOCK.domain.request.service.ClientRequestService;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalysisPersistenceService {

    private final AiTaskGuard taskGuard;
    private final CriteriaItemRepository criteriaItemRepository;
    private final JsonMapper mapper;
    private final ProjectService projectService;
    private final ClientRequestService clientRequestService;
    private final CriteriaVersionService criteriaVersionService;
    private final AnalysisRunRepository analysisRunRepository;
    private final AnalysisItemRepository analysisItemRepository;

    public RequestAnalysisRun getAnalysisRunById(Long id) {
        return analysisRunRepository.findById(id)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANALYSIS_NOT_FOUND));
    }

    @Transactional
    public AnalysisInput start(Long projectId, Long requestId, Long guestUserId) {
        taskGuard.lockOwner(guestUserId);
        projectService.getOwnedProject(projectId, guestUserId);

        ClientRequest request = clientRequestService.getClientRequestByIdAndProjectId(requestId, projectId);
        if (request.getRequestText() == null || request.getRequestText().isBlank()) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        if (analysisRunRepository.existsByClientRequestIdAndStatusIn(requestId,
                List.of(AiRunStatus.COMPLETED))) {
            throw new GeneralException(ErrorStatus.ANALYSIS_ALREADY_COMPLETED);
        }
        if (analysisRunRepository.existsByClientRequestIdAndStatusIn(requestId,
                List.of(AiRunStatus.PENDING, AiRunStatus.PROCESSING))) {
            throw new GeneralException(ErrorStatus.ANALYSIS_IN_PROGRESS);
        }
        taskGuard.requireIdle(guestUserId);
        CriteriaVersion criteriaVersion = criteriaVersionService.getLatestCriteriaVersionByProjectId(projectId);

        String baseline = criteriaVersion.getSourceText();
        var items = criteriaItemRepository.findAllByCriteriaVersionIdOrderByItemOrderAsc(criteriaVersion.getId());
        if (!items.isEmpty()) {
            if (criteriaVersion.getStatus() != CriteriaVersionStatus.CONFIRMED) {
                throw new GeneralException(ErrorStatus.CRITERIA_VERSION_NOT_CONFIRMED);
            }
            baseline = items.stream().map(item -> item.getTitle() + ": " + item.getContent())
                    .collect(Collectors.joining("\n"));
        }
        RequestAnalysisRun analysis = RequestAnalysisRun.builder()
                .clientRequest(request)
                .criteriaVersion(criteriaVersion)
                .status(AiRunStatus.PENDING)
                .promptVersion(RequestAnalysisClient.PROMPT_VERSION)
                .build();
        analysisRunRepository.save(analysis);
        return new AnalysisInput(analysis.getId(), baseline, request.getRequestText());
    }

    @Transactional
    public void markProcessing(Long id) {
        RequestAnalysisRun run = getAnalysisRunById(id);
        run.startProcessing();
    }

    @Transactional
    public void complete(Long id, AnalysisResult result, String model) {
        RequestAnalysisRun run = getAnalysisRunById(id);
        List<RequestAnalysisItem> items = IntStream.range(0, result.findings().size())
                .mapToObj(index -> {
                    AnalysisResult.Finding finding = result.findings().get(index);
                    return RequestAnalysisItem.builder()
                            .analysisRun(run)
                            .itemOrder(index + 1)
                            .title(finding.title())
                            .requestExcerpt(finding.requestExcerpt())
                            .classification(finding.type())
                            .reason(finding.reason())
                            .criteriaEvidence(finding.existingBaseline())
                            .suggestedQuestion(finding.suggestedQuestion())
                            .build();
                })
                .toList();
        analysisItemRepository.saveAll(items);
        run.complete(mapper.writeValueAsString(result), model);
    }

    @Transactional
    public void fail(Long id, String code, String message) {
        RequestAnalysisRun run = getAnalysisRunById(id);
        run.fail(code, message);
    }

    public record AnalysisInput(
            Long analysisId,
            String baseline,
            String requestText
    ) {
    }
}
