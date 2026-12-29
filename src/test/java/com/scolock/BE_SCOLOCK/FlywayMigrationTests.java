package com.scolock.BE_SCOLOCK;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.ActiveProfiles;

@EnabledIfEnvironmentVariable(named = "FLYWAY_TEST_MYSQL_PORT", matches = "[0-9]+")
@ActiveProfiles("test")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${FLYWAY_TEST_MYSQL_PORT}/scolock_flyway_test",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.datasource.username=${DB_USERNAME}",
        "spring.datasource.password=${DB_PASSWORD}"
})
class FlywayMigrationTests {

    @Test
    void requiresMemberOwnershipAndSkipsAppliedMigrations(
            @Autowired Flyway flyway, @Autowired JdbcTemplate jdbc) {
        assertThat(jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank",
                String.class)).startsWith("1", "2", "3");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM client_requests", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM projects", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT IS_NULLABLE FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'projects'
                  AND COLUMN_NAME = 'owner_id'
                """, String.class)).isEqualTo("NO");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'projects'
                  AND COLUMN_NAME = 'owner_id'
                  AND REFERENCED_TABLE_NAME = 'users' AND REFERENCED_COLUMN_NAME = 'id'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.TABLES
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'guest_users'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'projects'
                  AND COLUMN_NAME = 'guest_owner_id'
                """, Integer.class)).isZero();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    @Test
    void storesSignupSessionUsingMigratedTables(@Autowired SessionRepository<?> sessions) {
        verifySessionRoundTrip(sessions);
    }

    private static <S extends Session> void verifySessionRoundTrip(SessionRepository<S> sessions) {
        S session = sessions.createSession();
        session.setAttribute("pendingSignup", "signup-state");
        sessions.save(session);
        try {
            S saved = sessions.findById(session.getId());
            assertThat(saved.<String>getAttribute("pendingSignup")).isEqualTo("signup-state");
        } finally {
            sessions.deleteById(session.getId());
        }
    }
}
