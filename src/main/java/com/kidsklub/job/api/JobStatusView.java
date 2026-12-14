package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.job.domain.StepStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JobStatusView(
        UUID publicId,
        long projectId,
        int projectVersion,
        JobType jobType,
        JobStatus status,
        int progressPercent,
        JobStepType currentStepType,
        boolean cancelRequested,
        String failureReason,
        String requestedBy,
        Instant startedAt,
        Instant finishedAt,
        Instant createdAt,
        List<JobStepView> steps) {

    public record JobStepView(
            long stepId,
            JobStepType stepType,
            int stepOrder,
            ResourceClass resourceClass,
            StepStatus status,
            int attempt,
            int maxAttempts,
            int progressPercent,
            Instant notBefore,
            String leaseOwner,
            Instant leaseExpiresAt,
            String failureReason,
            Boolean failureRetryable,
            Instant startedAt,
            Instant finishedAt,
            Long durationMs,
            String outputSummary) {}
}