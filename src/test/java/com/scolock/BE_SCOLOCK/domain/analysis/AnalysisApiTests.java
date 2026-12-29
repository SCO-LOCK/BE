package com.scolock.BE_SCOLOCK.domain.analysis;

import com.scolock.BE_SCOLOCK.domain.MemberApiTestSupport;
import com.scolock.BE_SCOLOCK.domain.analysis.ai.RequestAnalysisClient;
import com.scolock.BE_SCOLOCK.domain.analysis.service.AnalysisWorker;
import com.scolock.BE_SCOLOCK.domain.analysis.service.AnalysisPersistenceService;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import org.springframework.core.task.TaskRejectedException;
import com.scolock.BE_SCOLOCK.domain.analysis.dto.AnalysisResult;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.mockito.Mockito.*;
import com.jayway.jsonpath.JsonPath;
import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisRun;
import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisItemRepository;
import com.scolock.BE_SCOLOCK.domain.analysis.enums.RequestAnalysisClassification;
import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisRunRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.domain.request.entity.ClientRequest;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AnalysisApiTests extends MemberApiTestSupport {

    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManager entityManager;
    @Autowired private AnalysisRunRepository analysisRunRepository;
    @Autowired private AnalysisItemRepository analysisItemRepository;

    @MockitoBean private RequestAnalysisClient aiClient;
    @MockitoBean private AnalysisWorker analysisWorker;
    @Autowired private AnalysisPersistenceService persistence;

    private Project project;
    private ClientRequest request;
    private CriteriaVersion criteria;

    @BeforeEach
    void setUp() {
        createMembers();
        when(aiClient.analyze(any(), anyString())).thenReturn(new AnalysisResult(java.util.List.of()));
        when(aiClient.modelName()).thenReturn("test-model");
        project = createProject(1L);
        request = ClientRequest.builder().project(project).requestText("버튼 색상 변경").build();
        criteria = CriteriaVersion.builder().project(project).versionNo(1).sourceText("제작 기준").build();
        entityManager.persist(request);
        entityManager.persist(criteria);
        entityManager.flush();
    }

    @Test
    void acceptsAnalysisWithoutWaitingForAi() throws Exception {
        String response = submit(project.getId(), request.getId())
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.code").value("COMMON202"))
                .andExpect(jsonPath("$.data.analysisId").isNumber())
                .andExpect(jsonPath("$.data.status").doesNotHaveJsonPath())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(response, "$.data.analysisId");
        entityManager.flush();
        entityManager.clear();
        RequestAnalysisRun saved = analysisRunRepository.findById(id.longValue()).orElseThrow();
        assertThat(saved.getClientRequest().getId()).isEqualTo(request.getId());
        assertThat(saved.getCriteriaVersion().getId()).isEqualTo(criteria.getId());
        assertThat(saved.getStatus()).isEqualTo(AiRunStatus.PENDING);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getResultJson()).isNull();
        verify(analysisWorker).analyze(new AnalysisPersistenceService.AnalysisInput(
                id.longValue(), "제작 기준", "버튼 색상 변경"));
        verifyNoInteractions(aiClient);
        assertThat(saved.getStartedAt()).isNull();
        assertThat(saved.getFinishedAt()).isNull();
        assertThat(analysisRunRepository.count()).isEqualTo(1);
    }

    @Test
    void recordsProcessingAndStartTimeWhenWorkerStarts() {
        var input = persistence.start(project.getId(), request.getId(), 1L);
        entityManager.flush();
        entityManager.clear();
        RequestAnalysisRun pending = analysisRunRepository.findById(input.analysisId()).orElseThrow();
        assertThat(pending.getStatus()).isEqualTo(AiRunStatus.PENDING);
        assertThat(pending.getStartedAt()).isNull();

        persistence.markProcessing(input.analysisId());
        entityManager.flush();
        entityManager.clear();

        RequestAnalysisRun processing = analysisRunRepository.findById(input.analysisId()).orElseThrow();
        assertThat(processing.getStatus()).isEqualTo(AiRunStatus.PROCESSING);
        assertThat(processing.getStartedAt()).isNotNull();
        assertThat(processing.getFinishedAt()).isNull();
    }

    @Test
    void selectsHighestVersionWithinProjectRegardlessOfInsertionOrder() throws Exception {
        CriteriaVersion latest = CriteriaVersion.builder().project(project).versionNo(3).sourceText("최신 기준").build();
        CriteriaVersion older = CriteriaVersion.builder().project(project).versionNo(2).sourceText("이전 기준").build();
        CriteriaVersion other = CriteriaVersion.builder().project(createProject(1L)).versionNo(10).build();
        entityManager.persist(latest);
        entityManager.persist(older);
        entityManager.persist(other);
        entityManager.flush();

        String response = submit(project.getId(), request.getId())
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(response, "$.data.analysisId");
        entityManager.flush();
        entityManager.clear();
        RequestAnalysisRun saved = analysisRunRepository.findById(id.longValue()).orElseThrow();
        assertThat(saved.getCriteriaVersion().getId()).isEqualTo(latest.getId());
    }

    @Test
    void rejectsMissingCriteriaEvenWhenAnotherProjectHasCriteria() throws Exception {
        entityManager.remove(criteria);
        CriteriaVersion other = CriteriaVersion.builder().project(createProject(1L)).versionNo(1).build();
        entityManager.persist(other);
        entityManager.flush();

        submit(project.getId(), request.getId())
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CRITERIA404"));
        assertThat(analysisRunRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "9223372036854775808"})
    void rejectsInvalidPathIds(String id) throws Exception {
        submit(id, request.getId()).andExpect(status().isBadRequest());
        submit(project.getId(), id).andExpect(status().isBadRequest());
        assertThat(analysisRunRepository.count()).isZero();
    }

    @Test
    void rejectsMissingResourcesWithoutSaving() throws Exception {
        submit(Long.MAX_VALUE, request.getId())
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT404"));
        submit(project.getId(), Long.MAX_VALUE)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REQUEST404"));
        assertThat(analysisRunRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(longs = {1L, 2L})
    void rejectsResourcesFromAnotherProjectWithoutSaving(long otherOwnerId) throws Exception {
        Project other = createProject(otherOwnerId);
        ClientRequest otherRequest = ClientRequest.builder().project(other).requestText("다른 요청").build();
        entityManager.persist(otherRequest);
        entityManager.flush();
        submit(project.getId(), otherRequest.getId())
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REQUEST404"));
        assertThat(analysisRunRepository.count()).isZero();
    }

    @Test
    void rejectsAnotherUsersProjectWithoutSaving() throws Exception {
        Project other = createProject(2L);
        submit(other.getId(), request.getId())
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT404"));
        assertThat(analysisRunRepository.count()).isZero();
    }

    @Test
    void hidesAnalysisResultsFromOtherMembers() throws Exception {
        var run = analysisRunRepository.saveAndFlush(RequestAnalysisRun.builder()
                .clientRequest(request).criteriaVersion(criteria).status(AiRunStatus.COMPLETED).build());

        mockMvc.perform(get("/analyses/{analysisId}", run.getId()).with(asMember(2L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ANALYSIS404"));
    }

    @Test
    void failurePreservesRequestAndAllowsRetry() throws Exception {
        String failureBody = submit(project.getId(), request.getId()).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data.errorCode").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.errorMessage").doesNotHaveJsonPath())
                .andReturn().getResponse().getContentAsString();
        Number failedId = JsonPath.read(failureBody, "$.data.analysisId");
        persistence.markProcessing(failedId.longValue());
        persistence.fail(failedId.longValue(), "AI_TIMEOUT", "시간 초과");
        RequestAnalysisRun failed = analysisRunRepository.findById(failedId.longValue()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(AiRunStatus.FAILED);
        assertThat(failed.getErrorCode()).isEqualTo("AI_TIMEOUT");
        assertThat(failed.getErrorMessage()).isEqualTo("시간 초과");
        assertThat(request.getRequestText()).isEqualTo("버튼 색상 변경");
        submit(project.getId(), request.getId()).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").doesNotHaveJsonPath());
        assertThat(analysisRunRepository.count()).isEqualTo(2);
    }

    @Test
    void persistsFindingsAndReturnsOnlyId() throws Exception {
        var finding = new AnalysisResult.Finding(RequestAnalysisClassification.MISSING_INFO,
                "색상 확인", "제작 기준", "버튼 색상 변경", "색상 값이 없습니다.", "어떤 색상으로 변경할까요?");

        var secondFinding = new AnalysisResult.Finding(RequestAnalysisClassification.TECH_CHECK,
                "구현 확인", "", null, "구현 가능 여부 확인이 필요합니다.", "지원 환경은 무엇인가요?");

        String body = submit(project.getId(), request.getId()).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.analysisId").isNumber())
                .andExpect(jsonPath("$.data.status").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data.findings").doesNotHaveJsonPath())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.data.analysisId");
        persistence.markProcessing(id.longValue());
        persistence.complete(id.longValue(), new AnalysisResult(java.util.List.of(finding, secondFinding)), "test-model");
        entityManager.flush();
        entityManager.clear();
        RequestAnalysisRun saved = analysisRunRepository.findById(id.longValue()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(AiRunStatus.COMPLETED);
        var result = JsonPath.parse(saved.getResultJson());
        assertThat(result.<String>read("$.findings[0].type")).isEqualTo("MISSING_INFO");
        assertThat(result.<String>read("$.findings[0].suggested_question"))
                .isEqualTo("어떤 색상으로 변경할까요?");
        assertThat(result.<java.util.List<?>>read("$.findings")).hasSize(2);
        var items = analysisItemRepository.findAllByAnalysisRunIdOrderByItemOrderAsc(id.longValue());
        assertThat(items).hasSize(2);
        mockMvc.perform(get("/analyses/{analysisId}", id).with(asMember(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].requestExcerpt").value(finding.requestExcerpt()))
                .andExpect(jsonPath("$.data.items[1].requestExcerpt").value(""))
                .andExpect(jsonPath("$.data.items[1].suggestedQuestion").value(secondFinding.suggestedQuestion()));
        var expected = java.util.List.of(finding, secondFinding);
        for (int index = 0; index < expected.size(); index++) {
            var item = items.get(index);
            var source = expected.get(index);
            assertThat(item.getAnalysisRun().getId()).isEqualTo(id.longValue());
            assertThat(item.getItemOrder()).isEqualTo(index + 1);
            assertThat(item.getTitle()).isEqualTo(source.title());
            assertThat(item.getClassification()).isEqualTo(source.type());
            assertThat(item.getRequestExcerpt()).isEqualTo(source.requestExcerpt());
            assertThat(item.getReason()).isEqualTo(source.reason());
            assertThat(item.getCriteriaEvidence()).isEqualTo(source.existingBaseline());
            assertThat(item.getSuggestedQuestion()).isEqualTo(source.suggestedQuestion());
        }
    }

    @Test
    void completesEmptyFindingsWithoutCreatingItems() {
        var input = persistence.start(project.getId(), request.getId(), 1L);
        persistence.markProcessing(input.analysisId());
        persistence.complete(input.analysisId(), new AnalysisResult(java.util.List.of()), "test-model");
        entityManager.flush();
        entityManager.clear();

        var saved = analysisRunRepository.findById(input.analysisId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(AiRunStatus.COMPLETED);
        assertThat(JsonPath.parse(saved.getResultJson()).<java.util.List<?>>read("$.findings")).isEmpty();
        assertThat(analysisItemRepository.findAllByAnalysisRunIdOrderByItemOrderAsc(input.analysisId())).isEmpty();
    }

    @Test
    void rejectsBlankStoredRequestWithoutCallingAi() throws Exception {
        ClientRequest blank = ClientRequest.builder().project(project).requestText("   ").build();
        entityManager.persist(blank);
        submit(project.getId(), blank.getId()).andExpect(status().isBadRequest());
        verify(aiClient, never()).analyze(any(), any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsCompletedAnalysisEvenWithNewCriteriaAndFailedHistory(boolean hasNewCriteriaAndFailedHistory) throws Exception {
        var input = persistence.start(project.getId(), request.getId(), 1L);
        persistence.markProcessing(input.analysisId());
        persistence.complete(input.analysisId(), new AnalysisResult(java.util.List.of()), "test-model");
        if (hasNewCriteriaAndFailedHistory) {
            entityManager.persist(CriteriaVersion.builder().project(project).versionNo(2)
                    .sourceText("변경된 제작 기준").build());
            analysisRunRepository.save(RequestAnalysisRun.builder().clientRequest(request).criteriaVersion(criteria)
                    .status(AiRunStatus.FAILED).build());
        }
        entityManager.flush();
        long countBefore = analysisRunRepository.count();

        submit(project.getId(), request.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ANALYSIS409_COMPLETED"))
                .andExpect(jsonPath("$.message").value("이미 분석이 완료된 요청입니다."));

        assertThat(analysisRunRepository.count()).isEqualTo(countBefore);
        verifyNoInteractions(analysisWorker, aiClient);
    }

    @ParameterizedTest
    @EnumSource(value = AiRunStatus.class, names = {"PENDING", "PROCESSING"})
    void rejectsDuplicateInProgressAnalysis(AiRunStatus analysisStatus) throws Exception {
        analysisRunRepository.save(RequestAnalysisRun.builder().clientRequest(request).criteriaVersion(criteria)
                .status(analysisStatus).build());
        submit(project.getId(), request.getId()).andExpect(status().isConflict());
        verify(aiClient, never()).analyze(any(), any());
    }

    @Test
    void marksRejectedTaskFailedAndAllowsRetry() throws Exception {
        doThrow(new TaskRejectedException("full")).doNothing().when(analysisWorker).analyze(any());
        submit(project.getId(), request.getId()).andExpect(status().isServiceUnavailable());
        RequestAnalysisRun failed = analysisRunRepository.findAll().getFirst();
        assertThat(failed.getStatus()).isEqualTo(AiRunStatus.FAILED);
        assertThat(failed.getErrorCode()).isEqualTo("ANALYSIS_UNAVAILABLE");
        assertThat(failed.getStartedAt()).isNull();
        assertThat(failed.getFinishedAt()).isNotNull();
        submit(project.getId(), request.getId()).andExpect(status().isAccepted());
    }

    private ResultActions submit(Object projectId, Object requestId) throws Exception {
        return mockMvc.perform(post("/projects/{projectId}/requests/{requestId}/analyses", projectId, requestId).with(asMember(1L)));
    }

    private Project createProject(Long ownerId) {
        Project result = Project.builder().owner(entityManager.getReference(User.class, ownerId))
                .name("테스트 프로젝트").build();
        entityManager.persist(result);
        entityManager.flush();
        return result;
    }
}
