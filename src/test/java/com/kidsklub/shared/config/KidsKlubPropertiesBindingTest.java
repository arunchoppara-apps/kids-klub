package com.kidsklub.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class KidsKlubPropertiesBindingTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesTestConfig.class)
            .withPropertyValues(
                    "spring.datasource.url=jdbc:h2:mem:props;MODE=MySQL;DB_CLOSE_DELAY=-1",
                    "spring.datasource.username=sa",
                    "spring.datasource.password=",
                    "spring.flyway.enabled=false",
                    "kidsklub.brand.name=Kids Klub Studio",
                    "kidsklub.brand.channel-brand=DoodleKlub",
                    "kidsklub.worker.poll-interval=5s",
                    "kidsklub.worker.lease-duration=2m",
                    "kidsklub.worker.permits.light=4",
                    "kidsklub.worker.permits.heavy=1",
                    "kidsklub.worker.permits.io=1",
                    "kidsklub.worker.min-free-disk=10GB",
                    "kidsklub.worker.scratch-dir=./scratch",
                    "kidsklub.retention.superseded-days=30",
                    "kidsklub.retention.failed-scratch-days=3",
                    "kidsklub.retention.job-days=180");

    @Test
    void rejectsUnknownNodeRole() {
        runner.withPropertyValues("kidsklub.node.roles=web,invalid")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @org.springframework.boot.context.properties.EnableConfigurationProperties(KidsKlubProperties.class)
    static class PropertiesTestConfig {}
}