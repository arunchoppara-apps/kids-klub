package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobType;
import java.util.UUID;

public record JobFailedEvent(UUID jobPublicId, long projectId, JobType jobType, String failureReason) {}