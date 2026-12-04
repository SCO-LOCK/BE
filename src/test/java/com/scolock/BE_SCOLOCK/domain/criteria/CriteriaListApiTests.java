package com.scolock.BE_SCOLOCK.domain.criteria;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static com.scolock.BE_SCOLOCK.domain.GuestApiRequests.asGuest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CriteriaListApiTests {

    @Autowired
    private JdbcIndexedSessionRepository sessions;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void createProjectWithTwoCriteriaVersions() {
        jdbc.update("""
                insert into guest_users (id, created_at, updated_at)
                values (1, current_timestamp, current_timestamp),
                       (2, current_timestamp, current_timestamp)
                """);
        jdbc.update("""
                insert into projects (id, guest_owner_id, name, created_at, updated_at)
                values (1, 1, '프로젝트', current_timestamp, current_timestamp)
                """);
        jdbc.update("""
                insert into criteria_versions (id, project_id, version_no, status, created_at, updated_at)
                values (20, 1, 1, 'CONFIRMED', current_timestamp, current_timestamp),
                       (10, 1, 2, 'DRAFT', current_timestamp, current_timestamp)
                """);
        addItem(20, 1, "이전 기준", "이전 내용");
    }

    @Test
    void returnsOnlyLatestVersionItemsInDisplayOrder() throws Exception {
        addItem(10, 2, "화면 비율", "16:9로 제작");
        addItem(10, 1, "영상 길이", "15초로 제작");

        mockMvc.perform(get("/projects/1/criteria").with(asGuest(sessions, 1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(1))
                .andExpect(jsonPath("$.data.versionNo").value(2))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].itemOrder").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("영상 길이"))
                .andExpect(jsonPath("$.data.items[0].content").value("15초로 제작"))
                .andExpect(jsonPath("$.data.items[1].itemOrder").value(2));
    }

    @Test
    void returnsEmptyListWhenLatestVersionHasNoItems() throws Exception {
        mockMvc.perform(get("/projects/1/criteria").with(asGuest(sessions, 1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    void rejectsAnotherUsersProject() throws Exception {
        jdbc.update("update projects set guest_owner_id = 2 where id = 1");

        mockMvc.perform(get("/projects/1/criteria").with(asGuest(sessions, 1L)))
                .andExpect(status().isForbidden());
    }

    private void addItem(int versionId, int order, String title, String content) {
        jdbc.update("""
                insert into criteria_items (criteria_version_id, item_order, title, content, created_at, updated_at)
                values (?, ?, ?, ?, current_timestamp, current_timestamp)
                """, versionId, order, title, content);
    }
}
