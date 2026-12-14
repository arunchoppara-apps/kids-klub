package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStepType;
import java.util.UUID;

public interface JobApi {

    JobRef createJob(CreateJobCommand command);

    void retry(UUID jobPublicId, JobStepType fromStep);

    void cancel(UUID jobPublicId);
}