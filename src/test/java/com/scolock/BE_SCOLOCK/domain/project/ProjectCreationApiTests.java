package com.scolock.BE_SCOLOCK.domain.project;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.s3.bucket=criteria-test")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProjectCreationApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private S3Client s3;

    @Test
    void createsProjectWithTextOnly() throws Exception {
        jdbc.update("""
                insert into users (id, kakao_id, created_at, updated_at)
                values (1, 1001, current_timestamp, current_timestamp)
                """);
        mockMvc.perform(multipart("/projects")
                        .param("name", "프로젝트")
                        .param("clientName", "고객")
                        .param("criteriaText", "제작 원문"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.data.projectId").isNumber())
                .andExpect(jsonPath("$.data.criteriaVersionID").isNumber());

        verifyNoInteractions(s3);
        assertThat(jdbc.queryForObject("""
                select v.source_text from criteria_versions v join projects p on p.id = v.project_id
                where p.owner_id = 1 and p.name = '프로젝트' and p.client_name = '고객' and v.version_no = 1
                """, String.class)).isEqualTo("제작 원문");
    }

    @Test
    void rejectsFieldsOverProjectInputLimits() throws Exception {
        mockMvc.perform(multipart("/projects")
                        .param("name", "가".repeat(31))
                        .param("clientName", "나".repeat(31))
                        .param("criteriaText", "다".repeat(2001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.name").isNotEmpty())
                .andExpect(jsonPath("$.data.clientName").isNotEmpty())
                .andExpect(jsonPath("$.data.criteriaText").isNotEmpty());
    }

    @Test
    void rejectsJsonProjectCreation() throws Exception {
        mockMvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"프로젝트","criteriaText":"제작 원문"}
                                """))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void requiresCriteriaTextOrFile() throws Exception {
        mockMvc.perform(multipart("/projects").param("name", "프로젝트"))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void uploadsFileOnlyRequestsAndLinksEveryObjectToFirstVersion(int count) throws Exception {
        jdbc.update("insert into users (id, kakao_id, created_at, updated_at) values (1, 1001, now(), now())");
        List<String> keys = new ArrayList<>();
        List<String> contents = new ArrayList<>();
        doAnswer(call -> {
            PutObjectRequest put = call.getArgument(0);
            RequestBody body = call.getArgument(1);
            assertThat(put.bucket()).isEqualTo("criteria-test");
            assertThat(put.contentType()).isEqualTo("text/plain");
            keys.add(put.key());
            try (var stream = body.contentStreamProvider().newStream()) {
                contents.add(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            }
            return null;
        }).when(s3).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        var request = multipart("/projects").param("name", "프로젝트");
        for (int i = 0; i < count; i++) {
            request.file(new MockMultipartFile("file", "원고.txt", "text/plain",
                    ("본문" + i).getBytes(StandardCharsets.UTF_8)));
        }
        mockMvc.perform(request).andExpect(status().isCreated());
        assertThat(keys).hasSize(count).doesNotHaveDuplicates();
        for (int i = 0; i < count; i++) {
            assertThat(contents.get(i)).isEqualTo("본문" + i);
        }
        assertThat(jdbc.queryForList("""
                select f.storage_key from criteria_files f join criteria_versions v on f.criteria_version_id = v.id
                join projects p on v.project_id = p.id where v.version_no = 1 and p.name = '프로젝트'
                and f.original_filename = '원고.txt' and f.mime_type = 'text/plain' and f.file_size_bytes = 7
                and f.text_extraction_status = 'PENDING'
                """, String.class)).containsExactlyInAnyOrderElementsOf(keys);

        TestTransaction.flagForRollback();
        TestTransaction.end();
        var deletes = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3, times(count)).deleteObject(deletes.capture());
        assertThat(deletes.getAllValues()).extracting(DeleteObjectRequest::key).containsExactlyInAnyOrderElementsOf(keys);
    }

    @Test
    void rejectsUnsupportedAttachmentBeforeSavingProject() throws Exception {
        jdbc.update("insert into users (id, kakao_id, created_at, updated_at) values (1, 1001, now(), now())");
        var valid = new MockMultipartFile("file", "brief.txt", "text/plain", new byte[]{65});
        var unsupported = new MockMultipartFile("file", "brief.docx", null, new byte[]{65});

        mockMvc.perform(multipart("/projects").file(valid).file(unsupported).param("name", "검증 실패"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(s3);
        assertThat(jdbc.queryForObject("select count(*) from projects where name = '검증 실패'", Long.class))
                .isZero();
    }

    @Test
    void rollsBackProjectWhenSecondUploadFails() throws Exception {
        jdbc.update("insert into users (id, kakao_id, created_at, updated_at) values (1, 1001, now(), now())");
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(null)
                .thenThrow(SdkClientException.create("Upload interrupted"));
        var file = new MockMultipartFile("file", "brief.txt", "text/plain", new byte[]{65});
        mockMvc.perform(multipart("/projects").file(file).file(file).param("name", "실패 사례"))
                .andExpect(status().isInternalServerError());

        TestTransaction.end();
        verify(s3, times(2)).deleteObject(any(DeleteObjectRequest.class));
        assertThat(jdbc.queryForObject("select count(*) from projects where name = '실패 사례'", Long.class))
                .isZero();
    }
}
