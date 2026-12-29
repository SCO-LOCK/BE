package com.scolock.BE_SCOLOCK.domain.project;

import com.scolock.BE_SCOLOCK.domain.MemberApiTestSupport;
import com.scolock.BE_SCOLOCK.domain.auth.service.AuthSessionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProjectDetailApiTests extends MemberApiTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void createProject() {
        createMembers();
        jdbc.update("""
                insert into projects (id, owner_id, name, created_at, updated_at)
                values (1, 1, '프로젝트', current_timestamp, current_timestamp)
                """);
        addVersion(1, "CONFIRMED");
    }

    @Test
    void returnsOnlyProjectAndClientNamesForConfirmedProject() throws Exception {
        mockMvc.perform(get("/projects/1").with(asMember(1L)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"code":"COMMON200","message":"요청이 성공했습니다.",
                         "data":{"projectName":"프로젝트","clientName":null}}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void rejectsProjectWhenLatestCriteriaVersionIsDraft() throws Exception {
        addVersion(2, "DRAFT");

        mockMvc.perform(get("/projects/1").with(asMember(1L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CRITERIA409"));
    }

    @Test
    void rejectsAnotherMembersConfirmedProject() throws Exception {
        mockMvc.perform(get("/projects/1").param("userId", "1").with(asMember(2L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT404"));
    }

    @Test
    void rejectsProjectAccessWithoutAccessToken() throws Exception {
        mockMvc.perform(get("/projects/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsProjectWithoutAMemberOwner() throws Exception {
        jdbc.update("update projects set owner_id = null where id = 1");

        mockMvc.perform(get("/projects/1").with(asMember(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT404"));
    }

    @Test
    void rejectsMemberWhoNoLongerHasRequiredConsent(@Autowired EntityManager entityManager) throws Exception {
        var device = asMember(1L);
        entityManager.flush();
        entityManager.clear();
        jdbc.update("update users set verified = false where id = 1");

        mockMvc.perform(get("/projects/1").with(device))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("COMMON401"));
    }

    @Test
    void logoutOnlyRevokesTheCurrentDevice(@Autowired AuthSessionService sessions) throws Exception {
        var laptop = login(1L);
        var phone = asMember(1L);

        mockMvc.perform(get("/projects/1").with(withAccessToken(laptop.accessToken())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/projects/1").with(phone))
                .andExpect(status().isOk());

        sessions.revokeSession(laptop.refreshToken());

        mockMvc.perform(get("/projects/1").with(withAccessToken(laptop.accessToken())))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/projects/1").with(phone))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectName").value("프로젝트"));
    }

    private void addVersion(int versionNo, String status) {
        jdbc.update("""
                insert into criteria_versions (project_id, version_no, status, created_at, updated_at)
                values (1, ?, ?, current_timestamp, current_timestamp)
                """, versionNo, status);
    }
}
