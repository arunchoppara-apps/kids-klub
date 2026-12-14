package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStepType;
import java.nio.file.Path;
import java.util.UUID;

public interface JobStepContext {

    long jobId();

    long stepId();

    long projectId();

    int projectVersion();

    JobStepType stepType();

    int attempt();

    String idempotencyKey(String suffix);

    void reportProgress(int percent);

    boolean isCancelled();

    Path scratchDir();
}