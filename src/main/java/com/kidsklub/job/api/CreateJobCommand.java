package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;

public record CreateJobCommand(
        long projectId,
        int projectVersion,
        JobType jobType,
        int priority,
        String requestedBy,
        JobStepType startStepType) {}