package com.kidsklub.job.service;

import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.shared.config.KidsKlubProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;

public class LeaseHeartbeat implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(LeaseHeartbeat.class);

    private final VideoJobStepRepository stepRepository;
    private final DatabaseTimeService databaseTime;
    private final Duration leaseDuration;
    private final long stepId;
    private final String leaseOwner;
    private final int attempt;
    private final AtomicBoolean lost = new AtomicBoolean(false);
    private final ScheduledFuture<?> future;
    private Instant lastSuccess = Instant.EPOCH;

    public LeaseHeartbeat(
            VideoJobStepRepository stepRepository,
            DatabaseTimeService databaseTime,
            KidsKlubProperties properties,
            TaskScheduler scheduler,
            long stepId,
            String leaseOwner,
            int attempt) {
        this.stepRepository = stepRepository;
        this.databaseTime = databaseTime;
        this.leaseDuration = properties.worker().leaseDuration();
        this.stepId = stepId;
        this.leaseOwner = leaseOwner;
        this.attempt = attempt;
        Duration interval = leaseDuration.dividedBy(3);
        this.future = scheduler.scheduleAtFixedRate(this::tick, interval);
        tick();
    }

    private void tick() {
        Instant now = databaseTime.now();
        Instant newExpiry = now.plus(leaseDuration);
        int updated = stepRepository.heartbeatFence(stepId, leaseOwner, attempt, newExpiry, now);
        if (updated == 1) {
            lastSuccess = now;
        } else {
            lost.set(true);
            log.warn("LEASE_LOST heartbeat stepId={} owner={} attempt={}", stepId, leaseOwner, attempt);
        }
    }

    public boolean leaseLost() {
        if (lost.get()) {
            return true;
        }
        Instant now = databaseTime.now();
        Duration since = Duration.between(lastSuccess, now);
        return lastSuccess != Instant.EPOCH && since.compareTo(leaseDuration.multipliedBy(2).dividedBy(3)) > 0;
    }

    @Override
    public void close() {
        future.cancel(true);
    }
}