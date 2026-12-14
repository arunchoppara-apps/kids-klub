package com.kidsklub.job.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.service.PipelineDefinition;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class StepPromotionServiceTest {

    private final StepPromotionService promotion = new StepPromotionService();

    @Test
    void promotesNextStepAndCompletesJobOnLastStep() {
        VideoJob job = new VideoJob();
        job.setStatus(JobStatus.RUNNING);
        job.setJobType(JobType.PRODUCTION);
        VideoJobStep first = step(job, 1, JobStepType.SCRIPT_GENERATION, StepStatus.RUNNING);
        VideoJobStep second = step(job, 2, JobStepType.DRAWING_PLAN, StepStatus.PENDING);
        job.getSteps().addAll(List.of(first, second));
        List<PipelineDefinition.StepSpec> pipeline = List.of(
                new PipelineDefinition.StepSpec(JobStepType.SCRIPT_GENERATION, com.kidsklub.job.domain.ResourceClass.LIGHT, 3),
                new PipelineDefinition.StepSpec(JobStepType.DRAWING_PLAN, com.kidsklub.job.domain.ResourceClass.LIGHT, 3));
        first.setStatus(StepStatus.SUCCEEDED);
        first.setFinishedAt(Instant.now());
        promotion.promoteAfterSuccess(job, first, pipeline);
        assertThat(second.getStatus()).isEqualTo(StepStatus.READY);
        assertThat(job.getCurrentStepType()).isEqualTo(JobStepType.DRAWING_PLAN);

        second.setStatus(StepStatus.SUCCEEDED);
        promotion.promoteAfterSuccess(job, second, pipeline);
        assertThat(job.getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(job.getProgressPercent()).isEqualTo(100);
        assertThat(job.getActiveProjectGuard()).isNull();
    }

    private static VideoJobStep step(VideoJob job, int order, JobStepType type, StepStatus status) {
        VideoJobStep step = new VideoJobStep();
        step.setJob(job);
        step.setStepOrder(order);
        step.setStepType(type);
        step.setStatus(status);
        step.setResourceClass(com.kidsklub.job.domain.ResourceClass.LIGHT);
        return step;
    }
}