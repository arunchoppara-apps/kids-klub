package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.ResourceClass;

public interface JobStepHandler {

    JobStepType stepType();

    ResourceClass resourceClass();

    StepResult execute(JobStepContext ctx) throws Exception;
}