package com.kidsklub.integration;

import com.kidsklub.shared.config.JpaAuditingConfig;
import com.kidsklub.shared.time.ClockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("flyway-h2")
@Import({JpaAuditingConfig.class, ClockConfig.class})
class RepositoryIntegrationH2IT extends RepositoryIntegrationSupport {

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