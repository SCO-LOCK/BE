package com.scolock.BE_SCOLOCK.domain.request;

import com.jayway.jsonpath.JsonPath;
import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisRun;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.domain.request.entity.ClientRequest;
import com.scolock.BE_SCOLOCK.domain.request.repository.ClientRequestRepository;
import com.scolock.BE_SCOLOCK.domain.guest.entity.GuestUser;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static com.scolock.BE_SCOLOCK.domain.GuestApiRequests.asGuest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClientRequestApiTests {

    @Autowired
    private JdbcIndexedSessionRepository sessions;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ClientRequestRepository clientRequestRepository;

    private Long projectId;

    @BeforeEach
    void setUp() {
        // 자동 증가 시퀀스나 테스트 실행 순서에 의존하지 않고 임시 사용자 ID를 준비한다.
        jdbcTemplate.update("""
                insert into guest_users (id, created_at, updated_at)
                values (1, current_timestamp, current_timestamp),
                       (2, current_timestamp, current_timestamp)
                """);
        projectId = createProject(1L);
    }

    @Test
    void listsOnlyProjectRequestsWithTheirLatestAnalysis() throws Exception {
        Project project = entityManager.getReference(Project.class, projectId);
        CriteriaVersion criteria = CriteriaVersion.builder().project(project).versionNo(1).build();
        entityManager.persist(criteria);
        ClientRequest analyzed = clientRequestRepository.save(
                ClientRequest.builder().project(project).requestText("첫 요청").build());
        entityManager.persist(RequestAnalysisRun.builder().clientRequest(analyzed).criteriaVersion(criteria)
                .status(AiRunStatus.FAILED).build());
        RequestAnalysisRun retry = RequestAnalysisRun.builder().clientRequest(analyzed).criteriaVersion(criteria)
                .status(AiRunStatus.PROCESSING).build();
        entityManager.persist(retry);
        ClientRequest pending = clientRequestRepository.save(
                ClientRequest.builder().project(project).requestText("다음 요청").build());
        Project other = entityManager.getReference(Project.class, createProject(1L));
        clientRequestRepository.save(ClientRequest.builder().project(other).requestText("다른 프로젝트 요청").build());

        mockMvc.perform(get("/projects/{projectId}/requests", projectId).with(asGuest(sessions, 1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requests.length()").value(2))
                .andExpect(jsonPath("$.data.requests[0].requestId").value(pending.getId()))
                .andExpect(jsonPath("$.data.requests[0].requestText").value("다음 요청"))
                .andExpect(jsonPath("$.data.requests[0].createdAt").isString())
                .andExpect(jsonPath("$.data.requests[0].latestAnalysisId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.requests[0].analysisStatus").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.requests[1].requestId").value(analyzed.getId()))
                .andExpect(jsonPath("$.data.requests[1].latestAnalysisId").value(retry.getId()))
                .andExpect(jsonPath("$.data.requests[1].analysisStatus").value("PROCESSING"));
    }

    @Test
    void returnsEmptyListForProjectWithoutRequests() throws Exception {
        mockMvc.perform(get("/projects/{projectId}/requests", projectId).with(asGuest(sessions, 1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requests").isArray())
                .andExpect(jsonPath("$.data.requests").isEmpty());
    }

    @Test
    void checksProjectBeforeListingRequests() throws Exception {
        mockMvc.perform(get("/projects/{projectId}/requests", createProject(2L)).with(asGuest(sessions, 1L)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/projects/{projectId}/requests", Long.MAX_VALUE).with(asGuest(sessions, 1L)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsRequestTextOver2000Characters() throws Exception {
        mockMvc.perform(post("/projects/{projectId}/requests", projectId).with(asGuest(sessions, 1L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestText\":\"%s\"}".formatted("가".repeat(2001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.requestText").isNotEmpty());
    }

    @Test
    void createsRequestAndPersistsProjectRelationshipAndCreatedAt() throws Exception {
        Instant beforeCreation = Instant.now();
        String response = mockMvc.perform(post("/projects/{projectId}/requests", projectId).with(asGuest(sessions, 1L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestText\":\"  버튼 색상을 변경해 주세요.\\n다음 주까지 부탁드립니다.  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.projectId").value(projectId))
                .andExpect(jsonPath("$.data.requestText").value("  버튼 색상을 변경해 주세요.\n다음 주까지 부탁드립니다.  "))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        Number id = JsonPath.read(response, "$.data.id");
        String createdAt = JsonPath.read(response, "$.data.createdAt");
        assertThat(createdAt).endsWith("Z");
        assertThat(Instant.parse(createdAt)).isBetween(beforeCreation, Instant.now());
        entityManager.flush();
        entityManager.clear();
        ClientRequest saved = clientRequestRepository.findById(id.longValue()).orElseThrow();
        assertThat(saved.getProject().getId()).isEqualTo(projectId);
        assertThat(saved.getProject().getGuestOwner().getId()).isEqualTo(1L);
        assertThat(saved.getRequestText()).isEqualTo("  버튼 색상을 변경해 주세요.\n다음 주까지 부탁드립니다.  ");
        // DB의 타임스탬프 정밀도 차이를 허용한다.
        assertThat(saved.getCreatedAt()).isCloseTo(Instant.parse(createdAt),
                org.assertj.core.api.Assertions.within(1, java.time.temporal.ChronoUnit.MILLIS));
        assertThat(clientRequestRepository.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"requestText\":null}", "{\"requestText\":\"\"}",
            "{\"requestText\":\" \\t\\n \"}"})
    void rejectsMissingOrBlankText(String body) throws Exception {
        mockMvc.perform(post("/projects/{projectId}/requests", projectId).with(asGuest(sessions, 1L))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON400"))
                .andExpect(jsonPath("$.data.requestText").isNotEmpty());
        assertThat(clientRequestRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "{", "{\"requestText\":{}}", "{\"requestText\":[]}"})
    void rejectsInvalidJsonOrMissingBody(String body) throws Exception {
        mockMvc.perform(post("/projects/{projectId}/requests", projectId).with(asGuest(sessions, 1L))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON400"));
        assertThat(clientRequestRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "9223372036854775808"})
    void rejectsInvalidProjectId(String id) throws Exception {
        mockMvc.perform(post("/projects/{projectId}/requests", id).with(asGuest(sessions, 1L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"requestText\":\"수정 요청\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON400"));
        assertThat(clientRequestRepository.count()).isZero();
    }

    @Test
    void rejectsNonexistentProject() throws Exception {
        mockMvc.perform(post("/projects/{projectId}/requests", Long.MAX_VALUE).with(asGuest(sessions, 1L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"requestText\":\"수정 요청\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT404"));
        assertThat(clientRequestRepository.count()).isZero();
    }

    @Test
    void rejectsAnotherUsersProject() throws Exception {
        Long otherProjectId = createProject(2L);
        mockMvc.perform(post("/projects/{projectId}/requests", otherProjectId).with(asGuest(sessions, 1L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"requestText\":\"수정 요청\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COMMON403"));
        assertThat(clientRequestRepository.count()).isZero();
    }

    @Test
    void documentsRequestAndSuccessAndErrorResponses() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/projects/{projectId}/requests'].post.summary")
                        .value("클라이언트 요청 사항 등록"))
                .andExpect(jsonPath("$.paths['/projects/{projectId}/requests'].post.requestBody.required").value(true))
                .andExpect(jsonPath("$.components.schemas.CreateClientRequestRequest.required[0]").value("requestText"))
                .andExpect(jsonPath("$.components.schemas.ClientRequestResponse.properties.createdAt").exists())
                .andExpect(jsonPath("$.components.schemas.ClientRequestResponse.properties.requestText").exists())
                .andExpect(jsonPath("$.components.schemas.ClientRequestResponse.properties.projectId").exists())
                .andExpect(jsonPath("$.components.schemas.ClientRequestResponse.properties.id").exists())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        var document = JsonPath.parse(body);
        String responses = "$.paths['/projects/{projectId}/requests'].post.responses";
        for (String code : java.util.List.of("400", "403", "404", "500")) {
            Object content = document.read(responses + "['" + code + "'].content['application/json']");
            assertThat(content).isNotNull();
        }
        // produces를 지정하지 않은 성공 응답은 미디어 타입 대신 반환 스키마를 검증한다.
        java.util.List<String> successRefs = document.read(responses + "['201'].content.*.schema['$ref']");
        assertThat(successRefs).hasSize(1);
        String successRef = successRefs.getFirst();
        String successSchema = successRef.substring(successRef.lastIndexOf('/') + 1);
        String dataRef = document.read("$.components.schemas['" + successSchema + "'].properties.data['$ref']");
        assertThat(dataRef).isEqualTo("#/components/schemas/ClientRequestResponse");
        String errorCode = document.read(responses + "['500'].content['application/json'].example.code");
        assertThat(errorCode).isEqualTo("COMMON500");
    }

    private Long createProject(Long ownerId) {
        Project project = Project.builder().guestOwner(entityManager.getReference(GuestUser.class, ownerId))
                .name("테스트 프로젝트").build();
        entityManager.persist(project);
        entityManager.flush();
        return project.getId();
    }
}
