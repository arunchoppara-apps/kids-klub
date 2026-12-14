package com.kidsklub.job.service;

import com.kidsklub.job.api.JobStatusView;
import com.kidsklub.job.api.JobSummaryView;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import java.util.List;

final class JobViewMapper {

    private JobViewMapper() {}

    static JobSummaryView toSummary(VideoJob job) {
        return new JobSummaryView(
                job.getPublicId(),
                job.getProjectId(),
                job.getJobType(),
                job.getStatus(),
                job.getProgressPercent(),
                job.getCurrentStepType(),
                job.getCreatedAt(),
                job.getFinishedAt());
    }

    static JobStatusView toStatus(VideoJob job, List<VideoJobStep> steps) {
        List<JobStatusView.JobStepView> stepViews = steps.stream().map(JobViewMapper::toStep).toList();
        return new JobStatusView(
                job.getPublicId(),
                job.getProjectId(),
                job.getProjectVersion(),
                job.getJobType(),
                job.getStatus(),
                job.getProgressPercent(),
                job.getCurrentStepType(),
                job.isCancelRequested(),
                job.getFailureReason(),
                job.getRequestedBy(),
                job.getStartedAt(),
                job.getFinishedAt(),
                job.getCreatedAt(),
                stepViews);
    }

    private static JobStatusView.JobStepView toStep(VideoJobStep step) {
        return new JobStatusView.JobStepView(
                step.getId(),
                step.getStepType(),
                step.getStepOrder(),
                step.getResourceClass(),
                step.getStatus(),
                step.getAttempt(),
                step.getMaxAttempts(),
                step.getProgressPercent(),
                step.getNotBefore(),
                step.getLeaseOwner(),
                step.getLeaseExpiresAt(),
                step.getFailureReason(),
                step.getFailureRetryable(),
                step.getStartedAt(),
                step.getFinishedAt(),
                step.getDurationMs(),
                step.getOutputSummary());
    }
}