package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobType;
import java.util.UUID;

public record JobCompletedEvent(UUID jobPublicId, long projectId, JobType jobType) {}