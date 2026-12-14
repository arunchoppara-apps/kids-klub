package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import java.time.Instant;
import java.util.UUID;

public record JobSummaryView(
        UUID publicId,
        long projectId,
        JobType jobType,
        JobStatus status,
        int progressPercent,
        JobStepType currentStepType,
        Instant createdAt,
        Instant finishedAt) {}