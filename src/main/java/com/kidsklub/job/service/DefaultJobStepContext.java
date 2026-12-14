package com.kidsklub.job.service;

import com.kidsklub.job.api.JobStepContext;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

public class DefaultJobStepContext implements JobStepContext {

    private final VideoJob job;
    private final VideoJobStep step;
    private final String leaseOwner;
    private final Path scratchDir;
    private final IntConsumer progressReporter;
    private final BooleanSupplier cancelled;

    public DefaultJobStepContext(
            VideoJob job,
            VideoJobStep step,
            String leaseOwner,
            Path scratchDir,
            IntConsumer progressReporter,
            BooleanSupplier cancelled) {
        this.job = Objects.requireNonNull(job);
        this.step = Objects.requireNonNull(step);
        this.leaseOwner = leaseOwner;
        this.scratchDir = scratchDir;
        this.progressReporter = progressReporter;
        this.cancelled = cancelled;
    }

    @Override
    public long jobId() {
        return job.getId();
    }

    @Override
    public long stepId() {
        return step.getId();
    }

    @Override
    public long projectId() {
        return job.getProjectId();
    }

    @Override
    public int projectVersion() {
        return job.getProjectVersion();
    }

    @Override
    public JobStepType stepType() {
        return step.getStepType();
    }

    @Override
    public int attempt() {
        return step.getAttempt();
    }

    @Override
    public String idempotencyKey(String suffix) {
        return step.getStepType().name().toLowerCase() + ":" + job.getProjectId() + ":" + job.getProjectVersion()
                + (suffix == null || suffix.isBlank() ? "" : ":" + suffix);
    }

    @Override
    public void reportProgress(int percent) {
        progressReporter.accept(percent);
    }

    @Override
    public boolean isCancelled() {
        return cancelled.getAsBoolean();
    }

    @Override
    public Path scratchDir() {
        return scratchDir;
    }

    String leaseOwner() {
        return leaseOwner;
    }
}