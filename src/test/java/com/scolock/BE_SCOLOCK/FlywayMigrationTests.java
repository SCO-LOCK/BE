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
@ActiveProfiles("mysql-test")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${FLYWAY_TEST_MYSQL_PORT}/scolock_flyway_test",
        "spring.ai.openai.api-key=test-key-not-used",
        "app.guest.allowed-origins=http://localhost:3000"
})
class FlywayMigrationTests {

    @Test
    void appliesSchemaWithoutLocalFixturesAndSkipsAppliedMigrations(
            @Autowired Flyway flyway, @Autowired JdbcTemplate jdbc) {
        assertThat(jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank",
                String.class)).startsWith("1", "2", "3", "4", "5", "6");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM client_requests", Integer.class)).isZero();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    @Test
    void storesGuestSessionUsingMigratedTables(@Autowired SessionRepository<?> sessions) {
        verifySessionRoundTrip(sessions);
    }

    private static <S extends Session> void verifySessionRoundTrip(SessionRepository<S> sessions) {
        S session = sessions.createSession();
        session.setAttribute("guestUserId", 42L);
        sessions.save(session);
        try {
            S saved = sessions.findById(session.getId());
            assertThat(saved.<Long>getAttribute("guestUserId")).isEqualTo(42L);
        } finally {
            sessions.deleteById(session.getId());
        }
    }
}
