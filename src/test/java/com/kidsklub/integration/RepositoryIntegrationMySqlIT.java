package com.kidsklub.integration;

import com.kidsklub.shared.config.JpaAuditingConfig;
import com.kidsklub.shared.time.ClockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({JpaAuditingConfig.class, ClockConfig.class})
class RepositoryIntegrationMySqlIT extends RepositoryIntegrationSupport {

    @Container
    @SuppressWarnings("resource")
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("kidsklub")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.flyway.locations", () -> "classpath:db/migration");
    }

    @Test
    void verifiesTopicDuplicateUniqueConstraint() {
        topicDuplicateUniqueConstraint();
    }

    @Test
    void verifiesActiveProjectGuardAllowsMultipleNulls() {
        activeProjectGuardAllowsMultipleNulls();
    }

    @Test
    void verifiesActiveProjectGuardRejectsSecondActiveJob() {
        activeProjectGuardRejectsSecondActiveJob();
    }

    @Test
    void verifiesConditionalClaimUpdate() {
        conditionalClaimUpdate();
    }

    @Test
    void verifiesOptimisticLockingOnVideoProject() {
        optimisticLockingOnVideoProject();
    }

    @Test
    void verifiesScriptCascadeToScenes() {
        scriptCascadeToScenes();
    }

    @Test
    void verifiesTopicPagination() {
        topicPagination();
    }
}