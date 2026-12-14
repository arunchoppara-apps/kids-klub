package com.kidsklub.integration;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import com.kidsklub.shared.config.JpaAuditingConfig;
import com.kidsklub.shared.time.ClockConfig;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("flyway-h2")
@Import({JpaAuditingConfig.class, ClockConfig.class})
class FlywayMigrationH2Test {

    @Autowired
    private DataSource dataSource;

    @Test
    void migrationsApplyAndCoreTablesExist() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Integer tables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'video_project'", Integer.class);
        assertThat(tables).isEqualTo(1);
        Integer flyway =
                jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '8'", Integer.class);
        assertThat(flyway).isEqualTo(1);
    }
}