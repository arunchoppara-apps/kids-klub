package com.kidsklub.job.service;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStatusMachine;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.StepStatusMachine;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.repository.VideoJobRepository;
import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.shared.config.ConditionalOnWorkerRole;
import java.time.Instant;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnWorkerRole
public class StaleLeaseRecovery {

    private static final Logger log = LoggerFactory.getLogger(StaleLeaseRecovery.class);

    private final VideoJobStepRepository stepRepository;
    private final VideoJobRepository jobRepository;
    private final DatabaseTimeService databaseTime;
    private final RetryPolicy retryPolicy;

    public StaleLeaseRecovery(
            VideoJobStepRepository stepRepository,
            VideoJobRepository jobRepository,
            DatabaseTimeService databaseTime,
            RetryPolicy retryPolicy) {
        this.stepRepository = stepRepository;
        this.jobRepository = jobRepository;
        this.databaseTime = databaseTime;
        this.retryPolicy = retryPolicy;
    }

    @Scheduled(cron = "0 * * * * *")
    @SchedulerLock(name = "StaleLeaseRecovery", lockAtMostFor = "PT5M")
    @Transactional
    public void recover() {
        Instant now = databaseTime.now();
        List<VideoJobStep> expired = stepRepository.findRunningWithExpiredLease(now);
        for (VideoJobStep step : expired) {
            recoverStep(step, now);
        }
    }

    private void recoverStep(VideoJobStep step, Instant now) {
        VideoJob job = step.getJob();
        log.info("Recovering expired lease stepId={} jobId={}", step.getId(), job.getId());
        if (job.isCancelRequested()) {
            StepStatusMachine.assertTransition(step.getStatus(), StepStatus.CANCELLED);
            step.setStatus(StepStatus.CANCELLED);
            step.setLeaseOwner(null);
            step.setLeaseExpiresAt(null);
            step.setFinishedAt(now);
        } else if (step.getAttempt() < step.getMaxAttempts()) {
            StepStatusMachine.assertTransition(step.getStatus(), StepStatus.READY);
            step.setStatus(StepStatus.READY);
            step.setLeaseOwner(null);
            step.setLeaseExpiresAt(null);
            step.setNotBefore(retryPolicy.nextReadyAt(step.getAttempt(), now));
        } else {
            StepStatusMachine.assertTransition(step.getStatus(), StepStatus.FAILED);
            step.setStatus(StepStatus.FAILED);
            step.setFailureReason("Lease expired");
            step.setLeaseOwner(null);
            step.setLeaseExpiresAt(null);
            step.setFinishedAt(now);
            if (job.getStatus() != JobStatus.FAILED) {
                JobStatusMachine.assertTransition(job.getStatus(), JobStatus.FAILED);
                job.setStatus(JobStatus.FAILED);
                job.setFailureReason("Lease expired on " + step.getStepType());
                job.setActiveProjectGuard(null);
                job.setFinishedAt(now);
            }
        }
        stepRepository.save(step);
        jobRepository.save(job);
    }
}