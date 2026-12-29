package com.scolock.BE_SCOLOCK.domain.project;

import com.scolock.BE_SCOLOCK.domain.MemberApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProjectListApiTests extends MemberApiTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void usesTheLatestCompletedCriteriaVersionForEachOwnedProject() throws Exception {
        createMembers();
        jdbc.update("""
                insert into projects (id, owner_id, name, created_at, updated_at)
                values (1, 1, '내 프로젝트', current_timestamp, current_timestamp),
                       (2, 2, '다른 프로젝트', current_timestamp, current_timestamp),
                       (3, null, '소유자 미지정', current_timestamp, current_timestamp)
                """);
        jdbc.update("""
                insert into criteria_versions (id, project_id, version_no, status, created_at, updated_at)
                values (1, 1, 1, 'CONFIRMED', current_timestamp, current_timestamp),
                       (2, 1, 2, 'DRAFT', current_timestamp, current_timestamp),
                       (3, 2, 2, 'CONFIRMED', current_timestamp, current_timestamp),
                       (4, 3, 1, 'CONFIRMED', current_timestamp, current_timestamp)
                """);
        completeExtraction(1);
        completeExtraction(3);
        completeExtraction(4);
        jdbc.update("""
                insert into criteria_extraction_runs (criteria_version_id, status, created_at, updated_at)
                values (2, 'PROCESSING', current_timestamp, current_timestamp)
                """);

        mockMvc.perform(get("/projects").with(asMember(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projects.length()").value(1))
                .andExpect(jsonPath("$.data.projects[0].projectId").value(1))
                .andExpect(jsonPath("$.data.projects[0].criteriaVersionStatus").value("CONFIRMED"));

        jdbc.update("update criteria_extraction_runs set status = 'COMPLETED' where criteria_version_id = 2");

        mockMvc.perform(get("/projects").with(asMember(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projects.length()").value(1))
                .andExpect(jsonPath("$.data.projects[0].projectId").value(1))
                .andExpect(jsonPath("$.data.projects[0].criteriaVersionStatus").value("DRAFT"));
    }

    private void completeExtraction(long versionId) {
        jdbc.update("""
                insert into criteria_extraction_runs (criteria_version_id, status, created_at, updated_at)
                values (?, 'COMPLETED', current_timestamp, current_timestamp)
                """, versionId);
    }
}
