package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStepType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JobProgressView(
        UUID publicId,
        JobStatus status,
        int progressPercent,
        JobStepType currentStepType,
        boolean active,
        List<StepProgress> steps) {

    public record StepProgress(JobStepType stepType, int stepOrder, String status, int progressPercent) {}

    public static JobProgressView from(JobStatusView view) {
        boolean active =
                view.status() == JobStatus.QUEUED
                        || view.status() == JobStatus.RUNNING
                        || view.status() == JobStatus.AWAITING_INPUT
                        || view.status() == JobStatus.CANCELLING;
        List<StepProgress> steps = view.steps().stream()
                .map(s -> new StepProgress(
                        s.stepType(),
                        s.stepOrder(),
                        s.status().name(),
                        s.progressPercent()))
                .toList();
        return new JobProgressView(
                view.publicId(),
                view.status(),
                view.progressPercent(),
                view.currentStepType(),
                active,
                steps);
    }
}