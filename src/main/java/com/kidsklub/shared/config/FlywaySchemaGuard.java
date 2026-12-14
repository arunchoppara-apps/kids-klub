package com.kidsklub.shared.config;

import jakarta.annotation.PostConstruct;
import java.sql.Connection;
import javax.sql.DataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * When Flyway is disabled on a worker node, verify the database schema is at least the expected version.
 */
@Slf4j
@Component
@ConditionalOnWorkerRole
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.flyway.enabled", havingValue = "false")
public class FlywaySchemaGuard {

    private final DataSource dataSource;

    @PostConstruct
    void verifySchemaVersion() {
        int version = readLatestAppliedVersion();
        if (version < FlywayConstants.EXPECTED_SCHEMA_VERSION) {
            throw new IllegalStateException("Database schema version " + version + " is below required "
                    + FlywayConstants.EXPECTED_SCHEMA_VERSION + "; run migrations on the web node first");
        }
        log.info("Flyway disabled; schema version {} meets minimum {}", version, FlywayConstants.EXPECTED_SCHEMA_VERSION);
    }

    private int readLatestAppliedVersion() {
        try (Connection connection = dataSource.getConnection();
                var statement = connection.createStatement();
                var rs = statement.executeQuery(
                        "SELECT COALESCE(MAX(CAST(version AS INTEGER)), 0) FROM flyway_schema_history WHERE success = TRUE")) {
            rs.next();
            return rs.getInt(1);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to read flyway_schema_history", ex);
        }
    }
}