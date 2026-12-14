package com.kidsklub.job.service;

import com.kidsklub.job.api.JobStepHandler;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.ResourceClass;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class JobStepRegistry {

    private final Map<JobStepType, JobStepHandler> handlers;

    public JobStepRegistry(List<JobStepHandler> discovered, PipelineDefinition pipelineDefinition) {
        Map<JobStepType, JobStepHandler> map = new HashMap<>();
        for (PipelineDefinition.StepSpec spec : pipelineDefinition.stepsFor(JobType.PRODUCTION)) {
            map.put(spec.stepType(), new NoOpStepHandler(spec.stepType(), spec.resourceClass()));
        }
        for (JobStepHandler handler : discovered) {
            map.put(handler.stepType(), handler);
        }
        for (PipelineDefinition.StepSpec spec : pipelineDefinition.stepsFor(JobType.PRODUCTION)) {
            if (!map.containsKey(spec.stepType())) {
                throw new IllegalStateException("No JobStepHandler registered for pipeline step " + spec.stepType());
            }
            ResourceClass expected = map.get(spec.stepType()).resourceClass();
            if (expected != spec.resourceClass()) {
                throw new IllegalStateException(
                        "Handler resource class mismatch for " + spec.stepType() + ": " + expected);
            }
        }
        this.handlers = Map.copyOf(map);
    }

    public JobStepHandler handler(JobStepType type) {
        JobStepHandler handler = handlers.get(type);
        if (handler == null) {
            throw new IllegalStateException("No handler for step type " + type);
        }
        return handler;
    }
}