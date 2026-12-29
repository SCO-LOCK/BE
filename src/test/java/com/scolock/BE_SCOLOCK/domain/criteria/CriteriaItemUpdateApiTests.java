package com.scolock.BE_SCOLOCK.domain.criteria;

import com.scolock.BE_SCOLOCK.domain.MemberApiTestSupport;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CriteriaItemUpdateApiTests extends MemberApiTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void createProjectsWithCriteria() {
        createMembers();
        jdbc.update("""
                insert into projects (id, owner_id, name, created_at, updated_at)
                values (1, 1, 'My project', current_timestamp, current_timestamp),
                       (2, 2, 'Other project', current_timestamp, current_timestamp)
                """);
        jdbc.update("""
                insert into criteria_versions (id, project_id, version_no, status, created_at, updated_at)
                values (10, 1, 2, 'DRAFT', current_timestamp, current_timestamp),
                       (20, 1, 1, 'CONFIRMED', current_timestamp, current_timestamp),
                       (30, 2, 1, 'DRAFT', current_timestamp, current_timestamp)
                """);
        jdbc.update("""
                insert into criteria_items (id, criteria_version_id, item_order, title, content, created_at, updated_at)
                values (101, 10, 1, 'Length', '15 seconds', TIMESTAMP '2020-01-01 00:00:00', TIMESTAMP '2020-01-01 00:00:00'),
                       (102, 10, 2, 'Aspect ratio', '16:9', TIMESTAMP '2020-01-01 00:00:00', TIMESTAMP '2020-01-01 00:00:00'),
                       (301, 30, 1, 'Other length', '60 seconds', TIMESTAMP '2020-01-01 00:00:00', TIMESTAMP '2020-01-01 00:00:00')
                """);
    }

    @Test
    void persistsChangesAndConfirmsTheDraft() throws Exception {
        Timestamp originalChangedItemTimestamp = updatedAt(101);
        Timestamp originalUnchangedItemTimestamp = updatedAt(102);

        updateItems(1, 102, 101)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON200"));

        // MockMvc joins the test transaction. Flush before inspecting the database.
        entityManager.flush();
        assertThat(jdbc.queryForMap("select title, content from criteria_items where id = 101"))
                .containsEntry("title", "Video length")
                .containsEntry("content", "30 seconds");
        assertThat(updatedAt(101)).isAfter(originalChangedItemTimestamp);
        assertThat(updatedAt(102)).isEqualTo(originalUnchangedItemTimestamp);
        assertThat(jdbc.queryForMap("select status, confirmed_at, version_no from criteria_versions where id = 10"))
                .containsEntry("status", "CONFIRMED")
                .containsEntry("version_no", 2)
                .hasEntrySatisfying("confirmed_at", value -> assertThat(value).isNotNull());
    }

    @Test
    void confirmsAnUnchangedDraftWithoutUpdatingItsItems() throws Exception {
        Timestamp firstItemTimestamp = updatedAt(101);
        Timestamp secondItemTimestamp = updatedAt(102);

        mockMvc.perform(put("/projects/{projectId}/criteria/confirm", 1).with(asMember(1L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[
                                  {"id":101,"title":"Length","content":"15 seconds"},
                                  {"id":102,"title":"Aspect ratio","content":"16:9"}
                                ]}
                                """))
                .andExpect(status().isOk());

        entityManager.flush();
        assertThat(jdbc.queryForMap("select status, confirmed_at from criteria_versions where id = 10"))
                .containsEntry("status", "CONFIRMED")
                .hasEntrySatisfying("confirmed_at", value -> assertThat(value).isNotNull());
        assertThat(updatedAt(101)).isEqualTo(firstItemTimestamp);
        assertThat(updatedAt(102)).isEqualTo(secondItemTimestamp);
    }

    @ParameterizedTest
    @CsvSource({
            "101, 400",
            "301, 404"
    })
    void rejectsDuplicateAndForeignItemIdsWithoutChangingTheDraft(int secondItemId, int expectedStatus)
            throws Exception {
        updateItems(1, 101, secondItemId)
                .andExpect(status().is(expectedStatus));

        entityManager.flush();
        assertThat(jdbc.queryForMap("select title, content from criteria_items where id = 101"))
                .containsEntry("title", "Length")
                .containsEntry("content", "15 seconds");
        assertThat(jdbc.queryForMap("select status, confirmed_at from criteria_versions where id = 10"))
                .containsEntry("status", "DRAFT")
                .containsEntry("confirmed_at", null);
    }

    @Test
    void rejectsAnIncompleteItemList() throws Exception {
        updateItems(1, 101)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON400"));
    }

    @Test
    void rejectsWhenTheLatestVersionIsConfirmedEvenWithAnOlderDraft() throws Exception {
        jdbc.update("update criteria_versions set status = 'DRAFT' where id = 20");
        jdbc.update("update criteria_versions set status = 'CONFIRMED' where id = 10");

        updateItems(1, 101, 102)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CRITERIA409_NOT_DRAFT"));
    }

    @Test
    void rejectsAProjectWithoutACriteriaVersion() throws Exception {
        jdbc.update("""
                insert into projects (id, owner_id, name, created_at, updated_at)
                values (3, 1, 'Project without criteria', current_timestamp, current_timestamp)
                """);

        updateItems(3, 101)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CRITERIA404"));
    }

    @Test
    void rejectsEditingAnotherUsersProject() throws Exception {
        updateItems(2, 301)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT404"));

        entityManager.flush();
        assertThat(jdbc.queryForObject("select content from criteria_items where id = 301", String.class))
                .isEqualTo("60 seconds");
        assertThat(jdbc.queryForObject("select status from criteria_versions where id = 30", String.class))
                .isEqualTo("DRAFT");
    }

    private ResultActions updateItems(int projectId, int... itemIds) throws Exception {
        var items = new java.util.StringJoiner(",");
        for (int itemId : itemIds) {
            items.add(itemId == 102
                    ? """
                      {"id":102,"title":"Aspect ratio","content":"16:9"}
                      """
                    : """
                      {"id":%d,"title":"Video length","content":"30 seconds"}
                      """.formatted(itemId));
        }
        return mockMvc.perform(put("/projects/{projectId}/criteria/confirm", projectId).with(asMember(1L))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"items":[%s]}
                        """.formatted(items)));
    }

    private Timestamp updatedAt(int itemId) {
        return jdbc.queryForObject("select updated_at from criteria_items where id = ?", Timestamp.class, itemId);
    }
}
