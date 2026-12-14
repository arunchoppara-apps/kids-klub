package com.kidsklub.job.service;

import com.kidsklub.shared.config.KidsKlubProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class RetryPolicy {

    private final Duration baseDelay;
    private final Duration maxDelay;

    public RetryPolicy(KidsKlubProperties properties) {
        this.baseDelay = properties.job().retryBaseDelay();
        this.maxDelay = properties.job().retryMaxDelay();
    }

    public Instant nextReadyAt(int attempt, Instant from) {
        long exp = Math.max(0, attempt - 1);
        double factor = Math.min(Math.pow(2, exp), maxDelay.toMillis() / (double) Math.max(1, baseDelay.toMillis()));
        long baseMs = (long) (baseDelay.toMillis() * factor);
        double jitter = 0.8 + ThreadLocalRandom.current().nextDouble() * 0.4;
        long delayMs = Math.min(maxDelay.toMillis(), Math.max(baseDelay.toMillis(), (long) (baseMs * jitter)));
        return from.plusMillis(delayMs);
    }
}