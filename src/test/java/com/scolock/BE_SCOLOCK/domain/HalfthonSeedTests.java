package com.scolock.BE_SCOLOCK.domain;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class HalfthonSeedTests extends MemberApiTestSupport {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    private void applySeed() {
        var populator = new ResourceDatabasePopulator(new ClassPathResource("db/local/R__halfthon_seed.sql"));
        populator.setSqlScriptEncoding("UTF-8");
        populator.execute(dataSource);
    }

    @Test
    void sampleProjectIsNotAutomaticallyAssignedToAnExistingAccount() {
        createMembers();
        applySeed();

        assertThat(jdbc.queryForObject("SELECT owner_id FROM projects WHERE id = 1", Long.class)).isNull();
    }

    @Test
    void initializesLinkedFixturesAndPreservesDataOnRestart() {
        createMembers();
        // 기존 회원의 프로젝트에 샘플을 적용해도 소유자가 바뀌지 않아야 한다.
        jdbc.update("""
                INSERT INTO projects (id, owner_id, name, created_at, updated_at)
                VALUES (1, 2, '회원 프로젝트', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """);
        applySeed();

        assertThat(jdbc.queryForObject("SELECT owner_id FROM projects WHERE id = 1", Long.class))
                .isEqualTo(2L);
        assertThat(
                jdbc.queryForObject("SELECT source_text FROM criteria_versions WHERE project_id = 1 AND version_no = 1",
                        String.class))
                .contains("[영상]", "15초", "9:16", "Instagram Reels 광고", "[스토리 / 구성]",
                        "[분위기 / 스타일]", "[인물]", "검은 정장", "[제품 / 브랜드]",
                        "[카메라 / 연출]", "[레퍼런스]", "[원고]", "현재 확정된 원고 사용");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM client_requests WHERE project_id = 1", Integer.class))
                .isEqualTo(8);
        assertThat(jdbc.queryForList("SELECT request_text FROM client_requests WHERE id IN (2, 3) ORDER BY id", String.class))
                .containsExactly("전체적으로 조금 더 트렌디하게 해주세요.", "전체적으로 조금 더 트렌디하게 해주세요.");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM request_analysis_runs", Integer.class)).isZero();

        jdbc.update("UPDATE projects SET name = '테스트 중 수정한 프로젝트 이름' WHERE id = 1");
        applySeed();

        assertThat(jdbc.queryForObject("SELECT owner_id FROM projects WHERE id = 1", Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM projects", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM criteria_versions", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM client_requests", Integer.class)).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT name FROM projects WHERE id = 1", String.class))
                .isEqualTo("테스트 중 수정한 프로젝트 이름");

        jdbc.update(
                "INSERT INTO client_requests (project_id, request_text, created_at, updated_at) VALUES (1, '추가 요청', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
        assertThat(jdbc.queryForObject("SELECT id FROM client_requests WHERE request_text = '추가 요청'", Long.class))
                .isGreaterThan(8L);
    }
}
