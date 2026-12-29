package com.scolock.BE_SCOLOCK.domain.criteria;

import com.scolock.BE_SCOLOCK.domain.MemberApiTestSupport;
import com.jayway.jsonpath.JsonPath;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaExtractionRunRepository;
import java.time.Duration;
import java.util.Base64;
import org.springframework.ai.chat.messages.UserMessage;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:tc:mysql:8.4.0:///criteria_extractions")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CriteriaExtractionApiTests extends MemberApiTestSupport {

    private static final String ENDPOINT = "/projects/1/criteria/extractions";
    private static final String TEXT = "영상 길이는 15초, 비율은 9:16으로 확정";
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired CriteriaExtractionRunRepository runs;
    @MockitoBean ChatModel model;
    @MockitoBean S3Client s3;

    @BeforeEach
    void prepare() {
        // 비동기 작업은 별도 트랜잭션에서 실행되므로 이전 테스트가 커밋한 픽스처를 정리한다.
        db.update("delete from criteria_items where criteria_version_id = 1");
        db.update("delete from criteria_files where criteria_version_id = 1");
        db.update("delete from criteria_extraction_runs where criteria_version_id = 1");
        db.update("delete from criteria_versions where id = 1");
        db.update("delete from projects where id in (1, 2)");
        db.update("delete from auth_sessions where user_id in (1, 2)");
        db.update("delete from users where id in (1, 2)");
        createMembers();
        db.update("insert into projects(id,owner_id,name,created_at,updated_at) values(1,1,'관리용 프로젝트명',now(),now())");
        db.update("""
                insert into criteria_versions(id,project_id,version_no,source_text,created_at,updated_at)
                values(1,1,1,?,now(),now())
                """, TEXT);
        db.update("""
                insert into criteria_files(id,criteria_version_id,storage_key,original_filename,mime_type,
                file_size_bytes,text_extraction_status,extracted_text,created_at,updated_at)
                values(7,1,'private-key','brief.pdf','application/pdf',70,'COMPLETED','길이 30초 확정',now(),now())
                """);
    }

    @Test
    void acceptsBeforeCompletionAndCommitsCandidatesTogether() throws Exception {
        var release = new CountDownLatch(1);
        when(model.call(any(Prompt.class))).thenAnswer(call -> {
            if (!release.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Worker did not run independently");
            }
            return response("""
                    {"baseline_candidates":[{"title":"비율","content":"9:16","source_ids":["source-text"]},
                    {"title":"영상 길이","content":"확인 필요: 원문은 15초, PDF는 30초입니다.",
                    "source_ids":["source-text","source-file-7"]}]}
                    """);
        });
        long id;
        try {
            id = submit();
            awaitStatus(id, "PROCESSING");
            mvc.perform(get(ENDPOINT + "/{id}", id).with(asMember(1L)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("PROCESSING"))
                    .andExpect(jsonPath("$.data.items").isEmpty());
            assertThat(submit()).isEqualTo(id);
            mvc.perform(post(ENDPOINT).with(asMember(1L))).andExpect(status().isConflict());
        } finally {
            release.countDown();
        }
        awaitStatus(id, "COMPLETED");
        mvc.perform(get(ENDPOINT + "/{id}", id).with(asMember(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.extractionRunId").value(id))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.errorCode").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.message").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].length()").value(4))
                .andExpect(jsonPath("$.data.items[0].id").isNumber())
                .andExpect(jsonPath("$.data.items[0].itemOrder").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("비율"))
                .andExpect(jsonPath("$.data.items[0].content").value("9:16"))
                .andExpect(jsonPath("$.data.items[1].itemOrder").value(2))
                .andExpect(jsonPath("$.data.items[1].title").value("영상 길이"));
        assertThat(db.queryForList("select content from criteria_items order by item_order", String.class))
                .containsExactly("9:16", "확인 필요: 원문은 15초, PDF는 30초입니다.");
        assertThat(db.queryForObject("select source_text from criteria_versions", String.class)).isEqualTo(TEXT);
        assertThat(db.queryForObject("select status from criteria_versions", String.class)).isEqualTo("DRAFT");
        assertThat(db.queryForObject("""
                select extracted_text from criteria_files where id=7 and delete_requested_at is null
                """, String.class)).isEqualTo("길이 30초 확정");
        verifyNoInteractions(s3);
        mvc.perform(post(ENDPOINT).with(asMember(1L))).andExpect(status().isConflict());
        var prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(prompt.capture());
        assertThat(prompt.getValue().getInstructions().get(1).getText())
                .contains(TEXT, "길이 30초 확정", "source-file-7").doesNotContain("private-key", "brief.pdf", "관리용 프로젝트명");
    }

    @Test
    void rejectsExtractionForAnotherMembersProjectBeforeCallingAi() throws Exception {
        mvc.perform(post(ENDPOINT).with(asMember(2L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT404"));
        assertThat(runs.count()).isZero();
        verifyNoInteractions(model);
    }

    @Test
    void pollingChecksProjectAndRunTogether() throws Exception {
        db.update("""
                insert into criteria_extraction_runs(id,criteria_version_id,status,created_at,updated_at)
                values(100,1,'PENDING',now(),now())
                """);
        mvc.perform(get(ENDPOINT + "/100").with(asMember(1L))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.items").isEmpty());
        mvc.perform(get("/projects/2/criteria/extractions/100").with(asMember(1L))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT404"));
        db.update("insert into projects(id,owner_id,name,created_at,updated_at) values(2,1,'다른 프로젝트',now(),now())");
        mvc.perform(get("/projects/2/criteria/extractions/100").with(asMember(1L))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EXTRACTION404"));
        mvc.perform(get(ENDPOINT + "/100").with(asMember(2L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT404"));
        verifyNoInteractions(model);
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 31})
    void enforcesTitleLengthLimit(int length) throws Exception {
        String title = "가".repeat(length);
        when(model.call(any(Prompt.class))).thenReturn(response("""
                {"baseline_candidates":[{"title":"%s","content":"흰색으로 확정","source_ids":["source-text"]}]}
                """.formatted(title)));
        long id = submit();
        if (length == 30) {
            awaitStatus(id, "COMPLETED");
            assertThat(db.queryForObject("select title from criteria_items", String.class)).isEqualTo(title);
        } else {
            awaitStatus(id, "FAILED");
            assertThat(runs.findById(id).orElseThrow().getErrorCode()).isEqualTo("AI_OUTPUT_INVALID");
            assertThat(db.queryForObject("select count(*) from criteria_items", Integer.class)).isZero();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[null]", "[{\"title\":\"비율\",\"content\":\"9:16\"},{\"title\":\" \",\"content\":\"15초\"}]",
            "[{\"title\":\"비율\",\"content\":\"9:16\",\"source_ids\":[\"other-project\"]}]"})
    void invalidOutputsFailWithoutSavingAnyCards(String candidates) throws Exception {
        when(model.call(any(Prompt.class))).thenReturn(response("{\"baseline_candidates\":" + candidates + "}"));
        long id = submit();
        awaitStatus(id, "FAILED");
        mvc.perform(get(ENDPOINT + "/{id}", id).with(asMember(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.errorCode").value("AI_OUTPUT_INVALID"))
                .andExpect(jsonPath("$.data.message").isNotEmpty())
                .andExpect(jsonPath("$.data.items").isEmpty());
        assertThat(db.queryForObject("select count(*) from criteria_items", Integer.class)).isZero();
        assertThat(db.queryForObject("select source_text from criteria_versions", String.class)).isEqualTo(TEXT);
        assertThat(db.queryForObject("select extracted_text from criteria_files", String.class)).isEqualTo("길이 30초 확정");
    }

    @Test
    void unreadableAttachmentBlocksEntireSubmission() throws Exception {
        db.update("update criteria_files set text_extraction_status='FAILED'");
        mvc.perform(post(ENDPOINT).with(asMember(1L))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("FILE_PARSE_FAILED"));
        assertThat(runs.count()).isZero();
        verifyNoInteractions(model);
    }

    @Test
    void sendsImageContentWithSourceIdForImageOnlyProject() throws Exception {
        db.update("update criteria_versions set source_text=null");
        db.update("""
                update criteria_files set mime_type='image/png', extracted_text=null,
                text_extraction_status='NOT_APPLICABLE'
                """);
        byte[] image = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jZQAAAABJRU5ErkJggg==");
        when(s3.getObjectAsBytes(org.mockito.ArgumentMatchers.<java.util.function.Consumer<GetObjectRequest.Builder>>any()))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), image));
        when(model.call(any(Prompt.class))).thenReturn(response("""
                {"baseline_candidates":[{"title":"자막","content":"흰색으로 확정","source_ids":["source-file-7"]}]}
                """));
        awaitStatus(submit(), "COMPLETED");
        var prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(prompt.capture());
        var message = (UserMessage) prompt.getValue().getInstructions().get(1);
        assertThat(message.getText()).isEqualTo("source-file-7");
        assertThat((byte[]) message.getMedia().getFirst().getData()).containsExactly(image);
    }

    @Test
    void locksFurtherManualRetriesAfterThreeFailedAttempts() throws Exception {
        when(model.call(any(Prompt.class))).thenReturn(response("{\"baseline_candidates\":[]}"));
        for (int attempt = 1; attempt <= 3; attempt++) {
            var body = mvc.perform(post(ENDPOINT).with(asMember(1L))).andExpect(status().isAccepted())
                    .andReturn().getResponse().getContentAsString();
            awaitStatus(((Number) JsonPath.read(body, "$.data.extractionRunId")).longValue(), "FAILED");
        }
        mvc.perform(post(ENDPOINT).with(asMember(1L))).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RETRY_LOCKED"));
        assertThat(runs.count()).isEqualTo(3);
    }

    private long submit() throws Exception {
        String body = mvc.perform(post(ENDPOINT).with(asMember(1L)).header("Idempotency-Key", "test-submit"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.data.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.data.extractionRunId")).longValue();
    }

    private void awaitStatus(long id, String status) {
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(runs.findById(id).orElseThrow().getStatus().name()).isEqualTo(status));
    }

    private ChatResponse response(String json) {
        var metadata = ChatGenerationMetadata.builder().finishReason("stop").build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(json), metadata)));
    }
}
