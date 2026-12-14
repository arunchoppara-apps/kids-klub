package com.kidsklub.job.service;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStatusMachine;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.StepStatusMachine;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class StepPromotionService {

    public void promoteAfterSuccess(
            VideoJob job, VideoJobStep completedStep, List<PipelineDefinition.StepSpec> pipeline) {
        JobStepType next = PipelineDefinition.nextStep(completedStep.getStepType(), pipeline);
        job.setCurrentStepType(next);
        job.setProgressPercent(PipelineDefinition.progressPercent(completedStep.getStepType(), pipeline));
        if (next == null) {
            JobStatusMachine.assertTransition(job.getStatus(), JobStatus.SUCCEEDED);
            job.setStatus(JobStatus.SUCCEEDED);
            job.setProgressPercent(100);
            job.setActiveProjectGuard(null);
            job.setFinishedAt(completedStep.getFinishedAt());
            return;
        }
        for (VideoJobStep step : job.getSteps()) {
            if (step.getStepType() == next) {
                StepStatusMachine.assertTransition(step.getStatus(), StepStatus.READY);
                step.setStatus(StepStatus.READY);
                break;
            }
        }
    }

    public VideoJobStep firstFailedStep(VideoJob job) {
        return job.getSteps().stream()
                .filter(s -> s.getStatus() == StepStatus.FAILED)
                .min(Comparator.comparingInt(VideoJobStep::getStepOrder))
                .orElse(null);
    }
}