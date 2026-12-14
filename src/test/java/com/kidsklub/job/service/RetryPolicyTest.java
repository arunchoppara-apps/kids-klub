package com.kidsklub.job.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.shared.config.KidsKlubProperties;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RetryPolicyTest {

    private final RetryPolicy policy =
            new RetryPolicy(new KidsKlubProperties(
                    new KidsKlubProperties.NodeProperties("web"),
                    new KidsKlubProperties.BrandProperties("b", "c"),
                    new KidsKlubProperties.WorkerProperties(
                            Duration.ofSeconds(5),
                            Duration.ofMinutes(2),
                            new KidsKlubProperties.WorkerPermits(4, 1, 1),
                            "10GB",
                            "./scratch"),
                    new KidsKlubProperties.RetentionProperties(30, 3, 180),
                    new KidsKlubProperties.PipelineProperties("SCRIPT_GENERATION"),
                    new KidsKlubProperties.JobEngineProperties(
                            Duration.ofMinutes(30), Duration.ofSeconds(5), Duration.ofMinutes(15), Duration.ofHours(24))));

    @Test
    void backoffIncreasesAndStaysWithinBounds() {
        Instant base = Instant.parse("2026-01-01T00:00:00Z");
        Instant a1 = policy.nextReadyAt(1, base);
        Instant a2 = policy.nextReadyAt(2, base);
        Instant a3 = policy.nextReadyAt(3, base);
        assertThat(a1).isAfter(base);
        assertThat(a2).isAfter(a1);
        assertThat(a3).isAfter(a2);
        assertThat(Duration.between(base, a3)).isLessThanOrEqualTo(Duration.ofMinutes(15));
    }
}