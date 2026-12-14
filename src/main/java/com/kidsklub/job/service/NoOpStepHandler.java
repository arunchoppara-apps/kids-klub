package com.kidsklub.job.service;

import com.kidsklub.job.api.JobStepContext;
import com.kidsklub.job.api.JobStepHandler;
import com.kidsklub.job.api.StepResult;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.ResourceClass;

/**
 * PLACEHOLDER handler for pipeline steps until real implementations land (Phase 5B+). Used for engine tests and dev
 * runs that stop at {@code kidsklub.pipeline.until-step}.
 */
public final class NoOpStepHandler implements JobStepHandler {

    private final JobStepType stepType;
    private final ResourceClass resourceClass;

    public NoOpStepHandler(JobStepType stepType, ResourceClass resourceClass) {
        this.stepType = stepType;
        this.resourceClass = resourceClass;
    }

    @Override
    public JobStepType stepType() {
        return stepType;
    }

    @Override
    public ResourceClass resourceClass() {
        return resourceClass;
    }

    @Override
    public StepResult execute(JobStepContext ctx) {
        return StepResult.succeeded("NoOp placeholder (" + stepType + ")");
    }
}