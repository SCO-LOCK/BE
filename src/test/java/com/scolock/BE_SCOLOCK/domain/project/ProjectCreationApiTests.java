package com.scolock.BE_SCOLOCK.domain.project;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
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
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static com.scolock.BE_SCOLOCK.domain.GuestApiRequests.asGuest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    private JdbcIndexedSessionRepository sessions;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private S3Client s3;

    @Test
    void createsProjectWithTextOnly() throws Exception {
        jdbc.update("""
                insert into guest_users (id, created_at, updated_at)
                values (1, current_timestamp, current_timestamp)
                """);
        mockMvc.perform(multipart("/projects").with(asGuest(sessions, 1L))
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
                where p.guest_owner_id = 1 and p.name = '프로젝트' and p.client_name = '고객' and v.version_no = 1
                """, String.class)).isEqualTo("제작 원문");
    }

    @Test
    void listsExistingUtcTimestampWithoutShiftingIt() throws Exception {
        jdbc.update("insert into guest_users (id, created_at, updated_at) values (1, now(), now())");
        jdbc.update("""
                insert into projects(id, guest_owner_id, name, created_at, updated_at)
                values (1, 1, 'UTC 프로젝트', '2026-12-05 07:53:43.874865', now())
                """);
        jdbc.update("""
                insert into criteria_versions(id, project_id, version_no, status, created_at, updated_at)
                values (1, 1, 1, 'DRAFT', now(), now())
                """);
        jdbc.update("""
                insert into criteria_extraction_runs(criteria_version_id, status, created_at, updated_at)
                values (1, 'COMPLETED', now(), now())
                """);

        mockMvc.perform(get("/projects").with(asGuest(sessions, 1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projects[0].createdAt").value("2026-12-05T07:53:43.874865Z"));
    }

    @Test
    void rejectsFieldsOverProjectInputLimits() throws Exception {
        mockMvc.perform(multipart("/projects").with(asGuest(sessions, 1L))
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
        mockMvc.perform(post("/projects").with(asGuest(sessions, 1L)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"프로젝트","criteriaText":"제작 원문"}
                                """))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void requiresCriteriaTextOrFile() throws Exception {
        jdbc.update("insert into guest_users (id, created_at, updated_at) values (1, now(), now())");
        mockMvc.perform(multipart("/projects").with(asGuest(sessions, 1L)).param("name", "프로젝트"))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void uploadsFileOnlyRequestsAndLinksEveryObjectToFirstVersion(int count) throws Exception {
        jdbc.update("insert into guest_users (id, created_at, updated_at) values (1, now(), now())");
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
        mockMvc.perform(request.with(asGuest(sessions, 1L))).andExpect(status().isCreated());
        assertThat(keys).hasSize(count).doesNotHaveDuplicates();
        for (int i = 0; i < count; i++) {
            assertThat(contents.get(i)).isEqualTo("본문" + i);
        }
        assertThat(jdbc.queryForList("""
                select f.storage_key from criteria_files f join criteria_versions v on f.criteria_version_id = v.id
                join projects p on v.project_id = p.id where v.version_no = 1 and p.name = '프로젝트'
                and f.original_filename = '원고.txt' and f.mime_type = 'text/plain' and f.file_size_bytes = 7
                and f.text_extraction_status = 'COMPLETED'
                """, String.class)).containsExactlyInAnyOrderElementsOf(keys);

        for (int i = 0; i < count; i++) {
            assertThat(jdbc.queryForObject("select extracted_text from criteria_files where storage_key = ?",
                    String.class, keys.get(i))).isEqualTo(contents.get(i));
        }

        TestTransaction.flagForRollback();
        TestTransaction.end();
        var deletes = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3, times(count)).deleteObject(deletes.capture());
        assertThat(deletes.getAllValues()).extracting(DeleteObjectRequest::key).containsExactlyInAnyOrderElementsOf(keys);
    }

    @Test
    void rejectsUnsupportedAttachmentBeforeSavingProject() throws Exception {
        jdbc.update("insert into guest_users (id, created_at, updated_at) values (1, now(), now())");
        var valid = new MockMultipartFile("file", "brief.txt", "text/plain", new byte[]{65});
        var unsupported = new MockMultipartFile("file", "brief.docx", null, new byte[]{65});

        mockMvc.perform(multipart("/projects").with(asGuest(sessions, 1L)).file(valid).file(unsupported).param("name", "검증 실패"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(s3);
        assertThat(jdbc.queryForObject("select count(*) from projects where name = '검증 실패'", Long.class))
                .isZero();
    }

    @Test
    void storesFullDocumentTextAndMarksImagesAsNotApplicable() throws Exception {
        jdbc.update("insert into guest_users (id, created_at, updated_at) values (1, now(), now())");
        String markdown = "# 제작 기준\r\n  한글과 공백  \n";
        var request = multipart("/projects").param("name", "여러 자료")
                .file(new MockMultipartFile("file", "brief.md", null,
                        ("\uFEFF" + markdown).getBytes(StandardCharsets.UTF_8)))
                .file(new MockMultipartFile("file", "brief.pdf", null, pdf(false)));
        for (String format : List.of("jpg", "png")) {
            request.file(new MockMultipartFile("file", "image." + format, null, image(format)));
        }
        mockMvc.perform(request.with(asGuest(sessions, 1L))).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select extracted_text from criteria_files where original_filename = 'brief.md'",
                String.class)).isEqualTo(markdown);
        assertThat(jdbc.queryForObject("select extracted_text from criteria_files where original_filename = 'brief.pdf'",
                String.class)).containsSubsequence("First page", "Second page");
        assertThat(jdbc.queryForObject("""
                select count(*) from criteria_files where mime_type like 'image/%'
                and extracted_text is null and text_extraction_status = 'NOT_APPLICABLE'
                """, Long.class)).isEqualTo(2L);
    }

    @Test
    void rejectsUnreadableOrMismatchedContentsBeforeAnyWrite() throws Exception {
        jdbc.update("insert into guest_users (id, created_at, updated_at) values (1, now(), now())");
        byte[] png = image("png");
        byte[] jpeg = image("jpg");
        var valid = new MockMultipartFile("file", "first.txt", null, new byte[]{65});
        record InvalidFile(String name, byte[] bytes, int status, String code) {}
        for (InvalidFile file : List.of(
                new InvalidFile("invalid.md", new byte[]{(byte) 0xff}, 400, "FILE_PARSE_FAILED"),
                new InvalidFile("binary.txt", new byte[]{65, 0, 66}, 400, "FILE_PARSE_FAILED"),
                new InvalidFile("image.pdf", pdf(true), 415, "UNSUPPORTED_FILE"),
                new InvalidFile("broken.pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII), 400, "FILE_PARSE_FAILED"),
                new InvalidFile("renamed.jpg", png, 415, "UNSUPPORTED_FILE"),
                new InvalidFile("broken.jpg", Arrays.copyOf(jpeg, jpeg.length - 2), 400, "FILE_PARSE_FAILED"),
                new InvalidFile("broken.png", Arrays.copyOf(png, png.length - 1), 400, "FILE_PARSE_FAILED"))) {
            mockMvc.perform(multipart("/projects").with(asGuest(sessions, 1L)).file(valid).param("name", "검증 실패")
                            .file(new MockMultipartFile("file", file.name(), null, file.bytes())))
                    .andExpect(status().is(file.status()))
                    .andExpect(jsonPath("$.code").value(file.code()));
        }
        verifyNoInteractions(s3);
        assertThat(jdbc.queryForObject("select count(*) from projects where name = '검증 실패'", Long.class))
                .isZero();
    }

    private byte[] pdf(boolean embedImage) throws Exception {
        try (var document = new PDDocument(); var output = new ByteArrayOutputStream()) {
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (String text : List.of("First page", "Second page")) {
                var page = new PDPage();
                document.addPage(page);
                try (var stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(font, 12);
                    stream.newLineAtOffset(20, 40);
                    stream.showText(text);
                    stream.endText();
                    if (embedImage && document.getNumberOfPages() == 2) {
                        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
                        stream.drawImage(LosslessFactory.createFromImage(document, image), 10, 10);
                    }
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] image(String format) throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }

    @Test
    void rollsBackProjectWhenSecondUploadFails() throws Exception {
        jdbc.update("insert into guest_users (id, created_at, updated_at) values (1, now(), now())");
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(null)
                .thenThrow(SdkClientException.create("Upload interrupted"));
        var file = new MockMultipartFile("file", "brief.txt", "text/plain", new byte[]{65});
        mockMvc.perform(multipart("/projects").with(asGuest(sessions, 1L)).file(file).file(file).param("name", "실패 사례"))
                .andExpect(status().isInternalServerError());

        TestTransaction.end();
        verify(s3, times(2)).deleteObject(any(DeleteObjectRequest.class));
        assertThat(jdbc.queryForObject("select count(*) from projects where name = '실패 사례'", Long.class))
                .isZero();
    }
}
