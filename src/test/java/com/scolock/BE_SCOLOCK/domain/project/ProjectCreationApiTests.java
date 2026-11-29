package com.scolock.BE_SCOLOCK.domain.project;

import org.junit.jupiter.api.Test;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProjectCreationApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {"name":"프로젝트","clientName":"고객","criteriaText":"제작 원문"}
            """,
            """
            {"name":"프로젝트","clientName":"고객","criteriaText":"제작 원문","file":null}
            """
    })
    void acceptsExistingRequestFieldsAndReturnsOriginalResponseFields(String request) throws Exception {
        jdbc.update("""
                insert into users (id, kakao_id, created_at, updated_at)
                values (1, 1001, current_timestamp, current_timestamp)
                """);
        mockMvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.data.projectId").isNumber())
                .andExpect(jsonPath("$.data.criteriaVersionID").isNumber());

        assertThat(jdbc.queryForObject("""
                select v.source_text from criteria_versions v join projects p on p.id = v.project_id
                where p.owner_id = 1 and p.name = '프로젝트' and p.client_name = '고객' and v.version_no = 1
                """, String.class)).isEqualTo("제작 원문");
    }

    @Test
    void rejectsFieldsOverProjectInputLimits() throws Exception {
        String request = """
                {"name":"%s","clientName":"%s","criteriaText":"%s"}
                """.formatted("가".repeat(31), "나".repeat(31), "다".repeat(2001));
        mockMvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.name").isNotEmpty())
                .andExpect(jsonPath("$.data.clientName").isNotEmpty())
                .andExpect(jsonPath("$.data.criteriaText").isNotEmpty());
    }
}
