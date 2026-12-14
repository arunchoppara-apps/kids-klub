package com.kidsklub.job.service;

import com.kidsklub.job.api.CreateJobCommand;
import com.kidsklub.job.api.JobApi;
import com.kidsklub.job.api.JobProgressView;
import com.kidsklub.job.api.JobQueryApi;
import com.kidsklub.job.api.JobRef;
import com.kidsklub.job.api.JobStatusView;
import com.kidsklub.job.api.JobSummaryView;
import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStatusMachine;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.StepStatusMachine;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.repository.VideoJobRepository;
import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.shared.exception.ConflictException;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DefaultJobService implements JobApi, JobQueryApi {

    private static final EnumSet<JobStatus> ACTIVE =
            EnumSet.of(JobStatus.QUEUED, JobStatus.RUNNING, JobStatus.AWAITING_INPUT, JobStatus.CANCELLING);

    private final VideoJobRepository jobRepository;
    private final VideoJobStepRepository stepRepository;
    private final PipelineDefinition pipelineDefinition;
    private final StepPromotionService promotionService;

    public DefaultJobService(
            VideoJobRepository jobRepository,
            VideoJobStepRepository stepRepository,
            PipelineDefinition pipelineDefinition,
            StepPromotionService promotionService) {
        this.jobRepository = jobRepository;
        this.stepRepository = stepRepository;
        this.pipelineDefinition = pipelineDefinition;
        this.promotionService = promotionService;
    }

    @Override
    @Transactional
    public JobRef createJob(CreateJobCommand command) {
        List<PipelineDefinition.StepSpec> specs = pipelineDefinition.stepsFor(command.jobType());
        if (specs.isEmpty()) {
            throw new IllegalArgumentException("Pipeline has no steps");
        }
        VideoJob job = new VideoJob();
        job.setProjectId(command.projectId());
        job.setProjectVersion(command.projectVersion());
        job.setJobType(command.jobType());
        job.setStatus(JobStatus.QUEUED);
        job.setPriority(command.priority());
        job.setProgressPercent(0);
        job.setCancelRequested(false);
        job.setActiveProjectGuard(guardValue(command.jobType(), command.projectId()));
        job.setRequestedBy(command.requestedBy());
        job.setStartStepType(command.startStepType() != null ? command.startStepType() : specs.get(0).stepType());
        job.setCurrentStepType(specs.get(0).stepType());

        int order = 1;
        boolean readyAssigned = false;
        for (PipelineDefinition.StepSpec spec : specs) {
            VideoJobStep step = new VideoJobStep();
            step.setJob(job);
            step.setStepType(spec.stepType());
            step.setStepOrder(order++);
            step.setResourceClass(spec.resourceClass());
            step.setMaxAttempts(spec.maxAttempts());
            step.setPriority(command.priority());
            step.setAttempt(0);
            step.setProgressPercent(0);
            if (!readyAssigned) {
                step.setStatus(StepStatus.READY);
                readyAssigned = true;
            } else {
                step.setStatus(StepStatus.PENDING);
            }
            job.getSteps().add(step);
        }
        try {
            jobRepository.saveAndFlush(job);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("an active job exists for this project");
        }
        return new JobRef(job.getId(), job.getPublicId());
    }

    @Override
    @Transactional
    public void retry(UUID jobPublicId, JobStepType fromStep) {
        VideoJob job = requireJob(jobPublicId);
        if (job.getActiveProjectGuard() == null) {
            job.setActiveProjectGuard(guardValue(job.getJobType(), job.getProjectId()));
            try {
                jobRepository.saveAndFlush(job);
            } catch (DataIntegrityViolationException ex) {
                throw new ConflictException("an active job exists for this project");
            }
        }
        List<VideoJobStep> steps = orderedSteps(job);
        JobStepType start = fromStep != null ? fromStep : Optional.ofNullable(promotionService.firstFailedStep(job))
                .map(VideoJobStep::getStepType)
                .orElseThrow(() -> new IllegalArgumentException("No failed step to retry"));
        int pivotOrder = steps.stream()
                .filter(s -> s.getStepType() == start)
                .mapToInt(VideoJobStep::getStepOrder)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Step not in job: " + start));
        for (VideoJobStep step : steps) {
            if (step.getStepOrder() < pivotOrder) {
                continue;
            }
            if (step.getStepOrder() == pivotOrder) {
                StepStatusMachine.assertTransition(step.getStatus(), StepStatus.READY);
                step.setStatus(StepStatus.READY);
                step.setAttempt(0);
                step.setFailureReason(null);
                step.setFailureRetryable(null);
                step.setNotBefore(null);
            } else {
                step.setStatus(StepStatus.PENDING);
                step.setAttempt(0);
                step.setFailureReason(null);
                step.setFailureRetryable(null);
            }
        }
        JobStatusMachine.assertTransition(job.getStatus(), JobStatus.RUNNING);
        job.setStatus(JobStatus.RUNNING);
        job.setFailureReason(null);
        job.setFinishedAt(null);
        job.setCancelRequested(false);
        job.setCurrentStepType(start);
        stepRepository.saveAll(steps);
        jobRepository.save(job);
    }

    @Override
    @Transactional
    public void cancel(UUID jobPublicId) {
        VideoJob job = requireJob(jobPublicId);
        if (job.getStatus() == JobStatus.SUCCEEDED
                || job.getStatus() == JobStatus.FAILED
                || job.getStatus() == JobStatus.CANCELLED) {
            return;
        }
        job.setCancelRequested(true);
        JobStatusMachine.assertTransition(job.getStatus(), JobStatus.CANCELLING);
        job.setStatus(JobStatus.CANCELLING);
        for (VideoJobStep step : orderedSteps(job)) {
            if (step.getStatus() == StepStatus.PENDING || step.getStatus() == StepStatus.READY) {
                StepStatusMachine.assertTransition(step.getStatus(), StepStatus.CANCELLED);
                step.setStatus(StepStatus.CANCELLED);
            }
        }
        boolean running = orderedSteps(job).stream().anyMatch(s -> s.getStatus() == StepStatus.RUNNING);
        if (!running) {
            JobStatusMachine.assertTransition(job.getStatus(), JobStatus.CANCELLED);
            job.setStatus(JobStatus.CANCELLED);
            job.setActiveProjectGuard(null);
        }
        stepRepository.saveAll(orderedSteps(job));
        jobRepository.save(job);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobSummaryView> listJobs(JobStatus status, JobType type, Pageable pageable) {
        return jobRepository.search(status, type, pageable).map(JobViewMapper::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public JobStatusView status(UUID jobPublicId) {
        return JobViewMapper.toStatus(requireJob(jobPublicId), orderedSteps(requireJob(jobPublicId)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<JobStatusView> findByPublicId(UUID jobPublicId) {
        return jobRepository.findByPublicId(jobPublicId).map(job -> JobViewMapper.toStatus(job, orderedSteps(job)));
    }

    @Override
    @Transactional(readOnly = true)
    public JobProgressView progress(UUID jobPublicId) {
        return JobProgressView.from(status(jobPublicId));
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveJobs() {
        return jobRepository.countByStatusIn(ACTIVE);
    }

    private VideoJob requireJob(UUID jobPublicId) {
        return jobRepository
                .findByPublicId(jobPublicId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found"));
    }

    private List<VideoJobStep> orderedSteps(VideoJob job) {
        return stepRepository.findByJobIdOrderByStepOrderAsc(job.getId());
    }

    private static Long guardValue(JobType type, long projectId) {
        return switch (type) {
            case PUBLISH -> -projectId;
            default -> projectId;
        };
    }
}