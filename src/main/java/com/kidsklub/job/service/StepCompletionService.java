package com.kidsklub.job.service;

import com.kidsklub.job.api.JobCompletedEvent;
import com.kidsklub.job.api.JobFailedEvent;
import com.kidsklub.job.api.StepResult;
import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStatusMachine;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.StepStatusMachine;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.repository.VideoJobRepository;
import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.shared.config.KidsKlubProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StepCompletionService {

    public enum CompletionOutcome {
        APPLIED,
        LEASE_LOST
    }

    private final VideoJobStepRepository stepRepository;
    private final VideoJobRepository jobRepository;
    private final StepPromotionService promotionService;
    private final RetryPolicy retryPolicy;
    private final PipelineDefinition pipelineDefinition;
    private final ApplicationEventPublisher events;
    private final List<StepOutputWriter> outputWriters;
    private final KidsKlubProperties properties;

    public StepCompletionService(
            VideoJobStepRepository stepRepository,
            VideoJobRepository jobRepository,
            StepPromotionService promotionService,
            RetryPolicy retryPolicy,
            PipelineDefinition pipelineDefinition,
            ApplicationEventPublisher events,
            List<StepOutputWriter> outputWriters,
            KidsKlubProperties properties) {
        this.stepRepository = stepRepository;
        this.jobRepository = jobRepository;
        this.promotionService = promotionService;
        this.retryPolicy = retryPolicy;
        this.pipelineDefinition = pipelineDefinition;
        this.events = events;
        this.outputWriters = outputWriters;
        this.properties = properties;
    }

    @Transactional
    public CompletionOutcome complete(StepCompletionRequest request) {
        VideoJobStep step = stepRepository.findById(request.stepId()).orElse(null);
        if (step == null) {
            return CompletionOutcome.LEASE_LOST;
        }
        if (step.getStatus() != StepStatus.RUNNING
                || !request.leaseOwner().equals(step.getLeaseOwner())
                || step.getAttempt() != request.attempt()) {
            return CompletionOutcome.LEASE_LOST;
        }
        VideoJob job = jobRepository.findById(step.getJob().getId()).orElseThrow();
        List<VideoJobStep> ordered = stepRepository.findByJobIdOrderByStepOrderAsc(job.getId());
        job.getSteps().clear();
        job.getSteps().addAll(ordered);
        final VideoJobStep activeStep =
                ordered.stream().filter(s -> s.getId().equals(request.stepId())).findFirst().orElse(step);
        List<PipelineDefinition.StepSpec> pipeline = pipelineDefinition.stepsFor(job.getJobType());
        Instant finishedAt = request.finishedAt();
        long durationMs = activeStep.getStartedAt() == null
                ? 0
                : Duration.between(activeStep.getStartedAt(), finishedAt).toMillis();

        outputWriters.forEach(w -> w.writeOutputs(job, activeStep, request.result()));

        StepResult result = request.result();
        switch (result.outcome()) {
            case SUCCEEDED, SKIPPED -> {
                StepStatusMachine.assertTransition(activeStep.getStatus(), toTerminal(result.outcome()));
                activeStep.setStatus(toTerminal(result.outcome()));
                activeStep.setProgressPercent(100);
                activeStep.setOutputSummary(result.message());
                clearLease(activeStep);
                activeStep.setFinishedAt(finishedAt);
                activeStep.setDurationMs(durationMs);
                if (job.getStatus() == JobStatus.QUEUED) {
                    JobStatusMachine.assertTransition(job.getStatus(), JobStatus.RUNNING);
                    job.setStatus(JobStatus.RUNNING);
                    job.setStartedAt(finishedAt);
                }
                if (job.getStatus() == JobStatus.AWAITING_INPUT) {
                    JobStatusMachine.assertTransition(job.getStatus(), JobStatus.RUNNING);
                    job.setStatus(JobStatus.RUNNING);
                }
                promotionService.promoteAfterSuccess(job, activeStep, pipeline);
                if (job.getStatus() == JobStatus.SUCCEEDED) {
                    events.publishEvent(new JobCompletedEvent(job.getPublicId(), job.getProjectId(), job.getJobType()));
                }
            }
            case AWAITING_INPUT -> {
                StepStatusMachine.assertTransition(activeStep.getStatus(), StepStatus.AWAITING_INPUT);
                activeStep.setStatus(StepStatus.AWAITING_INPUT);
                activeStep.setOutputSummary(result.message());
                clearLease(activeStep);
                activeStep.setFinishedAt(finishedAt);
                activeStep.setDurationMs(durationMs);
                JobStatusMachine.assertTransition(job.getStatus(), JobStatus.AWAITING_INPUT);
                job.setStatus(JobStatus.AWAITING_INPUT);
                job.setCurrentStepType(activeStep.getStepType());
            }
            case DEFERRED ->
                    applyDeferred(
                            job,
                            activeStep,
                            result,
                            finishedAt,
                            durationMs,
                            request.revertAttempt(),
                            failureReasonIfAny(request));
            default -> throw new IllegalStateException("Unhandled outcome " + result.outcome());
        }
        stepRepository.save(activeStep);
        jobRepository.save(job);
        maybeFinishCancellation(job);
        return CompletionOutcome.APPLIED;
    }

    @Transactional
    public CompletionOutcome failStep(
            long stepId,
            String leaseOwner,
            int attempt,
            String failureReason,
            boolean retryable,
            Instant now) {
        VideoJobStep step = stepRepository.findById(stepId).orElse(null);
        if (step == null
                || step.getStatus() != StepStatus.RUNNING
                || !leaseOwner.equals(step.getLeaseOwner())
                || step.getAttempt() != attempt) {
            return CompletionOutcome.LEASE_LOST;
        }
        VideoJob job = step.getJob();
        if (retryable && step.getAttempt() < step.getMaxAttempts()) {
            StepStatusMachine.assertTransition(step.getStatus(), StepStatus.READY);
            step.setStatus(StepStatus.READY);
            step.setFailureReason(truncate(failureReason));
            step.setFailureRetryable(true);
            step.setNotBefore(retryPolicy.nextReadyAt(step.getAttempt(), now));
            clearLease(step);
            step.setFinishedAt(null);
            step.setDurationMs(null);
        } else {
            StepStatusMachine.assertTransition(step.getStatus(), StepStatus.FAILED);
            step.setStatus(StepStatus.FAILED);
            step.setFailureReason(truncate(failureReason));
            step.setFailureRetryable(retryable);
            clearLease(step);
            step.setFinishedAt(now);
            if (step.getStartedAt() != null) {
                step.setDurationMs(Duration.between(step.getStartedAt(), now).toMillis());
            }
            JobStatusMachine.assertTransition(job.getStatus(), JobStatus.FAILED);
            job.setStatus(JobStatus.FAILED);
            job.setFailureReason(truncate(failureReason));
            job.setActiveProjectGuard(null);
            job.setFinishedAt(now);
            events.publishEvent(
                    new JobFailedEvent(job.getPublicId(), job.getProjectId(), job.getJobType(), job.getFailureReason()));
        }
        stepRepository.save(step);
        jobRepository.save(job);
        maybeFinishCancellation(job);
        return CompletionOutcome.APPLIED;
    }

    @Transactional
    public CompletionOutcome deferQuota(
            long stepId, String leaseOwner, int attempt, Instant notBefore, String reason, Instant now) {
        VideoJobStep step = stepRepository.findById(stepId).orElse(null);
        if (step == null
                || step.getStatus() != StepStatus.RUNNING
                || !leaseOwner.equals(step.getLeaseOwner())
                || step.getAttempt() != attempt) {
            return CompletionOutcome.LEASE_LOST;
        }
        applyDeferred(step.getJob(), step, StepResult.deferred(notBefore, reason), now, 0L, true, reason);
        stepRepository.save(step);
        jobRepository.save(step.getJob());
        return CompletionOutcome.APPLIED;
    }

    @Transactional
    public CompletionOutcome markCancelled(
            long stepId, String leaseOwner, int attempt, Instant now, String reason) {
        VideoJobStep step = stepRepository.findById(stepId).orElse(null);
        if (step == null
                || step.getStatus() != StepStatus.RUNNING
                || !leaseOwner.equals(step.getLeaseOwner())
                || step.getAttempt() != attempt) {
            return CompletionOutcome.LEASE_LOST;
        }
        VideoJob job = step.getJob();
        StepStatusMachine.assertTransition(step.getStatus(), StepStatus.CANCELLED);
        step.setStatus(StepStatus.CANCELLED);
        step.setFailureReason(truncate(reason));
        clearLease(step);
        step.setFinishedAt(now);
        stepRepository.save(step);
        jobRepository.save(job);
        maybeFinishCancellation(job);
        return CompletionOutcome.APPLIED;
    }

    private static String failureReasonIfAny(StepCompletionRequest request) {
        return request.failureReason();
    }

    private void applyDeferred(
            VideoJob job,
            VideoJobStep step,
            StepResult result,
            Instant finishedAt,
            long durationMs,
            boolean revertAttempt,
            String unused) {
        Instant notBefore = Optional.ofNullable(result.notBefore()).orElse(finishedAt);
        Instant maxAge = step.getCreatedAt().plus(properties.job().maxDeferralAge());
        if (notBefore.isAfter(maxAge)) {
            StepStatusMachine.assertTransition(step.getStatus(), StepStatus.FAILED);
            step.setStatus(StepStatus.FAILED);
            step.setFailureReason("Deferral window exceeded");
            clearLease(step);
            step.setFinishedAt(finishedAt);
            JobStatusMachine.assertTransition(job.getStatus(), JobStatus.FAILED);
            job.setStatus(JobStatus.FAILED);
            job.setFailureReason("Deferral window exceeded");
            job.setActiveProjectGuard(null);
            job.setFinishedAt(finishedAt);
            events.publishEvent(
                    new JobFailedEvent(job.getPublicId(), job.getProjectId(), job.getJobType(), job.getFailureReason()));
            return;
        }
        StepStatusMachine.assertTransition(step.getStatus(), StepStatus.READY);
        step.setStatus(StepStatus.READY);
        step.setNotBefore(notBefore);
        step.setOutputSummary(result.message());
        clearLease(step);
        step.setFinishedAt(null);
        step.setDurationMs(durationMs > 0 ? durationMs : null);
        if (revertAttempt && step.getAttempt() > 0) {
            step.setAttempt(step.getAttempt() - 1);
        }
        if (job.getStatus() == JobStatus.QUEUED) {
            JobStatusMachine.assertTransition(job.getStatus(), JobStatus.RUNNING);
            job.setStatus(JobStatus.RUNNING);
            job.setStartedAt(finishedAt);
        }
        job.setCurrentStepType(step.getStepType());
    }

    private void maybeFinishCancellation(VideoJob job) {
        if (!job.isCancelRequested() || job.getStatus() == JobStatus.FAILED) {
            return;
        }
        boolean runningLeft = job.getSteps().stream().anyMatch(s -> s.getStatus() == StepStatus.RUNNING);
        boolean pendingLeft = job.getSteps().stream()
                .anyMatch(s ->
                        s.getStatus() == StepStatus.READY
                                || s.getStatus() == StepStatus.PENDING
                                || s.getStatus() == StepStatus.AWAITING_INPUT);
        if (!runningLeft && !pendingLeft) {
            JobStatusMachine.assertTransition(job.getStatus(), JobStatus.CANCELLED);
            job.setStatus(JobStatus.CANCELLED);
            job.setActiveProjectGuard(null);
            job.setFinishedAt(Instant.now());
        } else if (job.getStatus() != JobStatus.CANCELLING && job.getStatus() != JobStatus.CANCELLED) {
            JobStatusMachine.assertTransition(job.getStatus(), JobStatus.CANCELLING);
            job.setStatus(JobStatus.CANCELLING);
        }
    }

    private static StepStatus toTerminal(StepResult.Outcome outcome) {
        return outcome == StepResult.Outcome.SKIPPED ? StepStatus.SKIPPED : StepStatus.SUCCEEDED;
    }

    private static void clearLease(VideoJobStep step) {
        step.setLeaseOwner(null);
        step.setLeaseExpiresAt(null);
        step.setHeartbeatAt(null);
    }

    private static String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= 2000 ? message : message.substring(0, 2000);
    }
}