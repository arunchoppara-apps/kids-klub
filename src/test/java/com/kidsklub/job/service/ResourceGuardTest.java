package com.kidsklub.job.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.shared.config.KidsKlubProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class ResourceGuardTest {

    @Test
    void parsesDataSizes() {
        assertThat(ResourceGuard.parseDataSize("10GB")).isEqualTo(10L * 1024 * 1024 * 1024);
        assertThat(ResourceGuard.parseDataSize("512MB")).isEqualTo(512L * 1024 * 1024);
    }

    @Test
    void okWhenScratchExists() {
        ResourceGuard guard = new ResourceGuard(new KidsKlubProperties(
                new KidsKlubProperties.NodeProperties("web"),
                new KidsKlubProperties.BrandProperties("b", "c"),
                new KidsKlubProperties.WorkerProperties(
                        Duration.ofSeconds(5),
                        Duration.ofMinutes(2),
                        new KidsKlubProperties.WorkerPermits(4, 1, 1),
                        "1MB",
                        System.getProperty("java.io.tmpdir")),
                new KidsKlubProperties.RetentionProperties(30, 3, 180),
                new KidsKlubProperties.PipelineProperties("SCRIPT_GENERATION"),
                new KidsKlubProperties.JobEngineProperties(
                        Duration.ofMinutes(30), Duration.ofSeconds(5), Duration.ofMinutes(15), Duration.ofHours(24))));
        assertThat(guard.ok()).isTrue();
    }
}