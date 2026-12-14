package com.kidsklub.job.service;

import com.kidsklub.job.api.JobStepContext;
import com.kidsklub.job.api.JobStepHandler;
import com.kidsklub.job.api.StepResult;
import com.kidsklub.job.domain.VideoJob;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.repository.VideoJobRepository;
import com.kidsklub.job.repository.VideoJobStepRepository;
import com.kidsklub.shared.config.KidsKlubProperties;
import com.kidsklub.shared.exception.ExternalServiceException;
import com.kidsklub.shared.exception.ProcessTimeoutException;
import com.kidsklub.shared.exception.QuotaExceededException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

@Service
public class StepExecutor {

    private static final Logger log = LoggerFactory.getLogger(StepExecutor.class);

    private final JobStepRegistry registry;
    private final StepCompletionService completionService;
    private final VideoJobRepository jobRepository;
    private final VideoJobStepRepository stepRepository;
    private final DatabaseTimeService databaseTime;
    private final KidsKlubProperties properties;
    private final TaskScheduler taskScheduler;
    private final ApplicationEventPublisher events;
    private final Map<Long, Future<?>> running = new ConcurrentHashMap<>();
    private final ExecutorService timeouts =
            Executors.newCachedThreadPool(Thread.ofVirtual().name("step-timeout-", 0).factory());

    public StepExecutor(
            JobStepRegistry registry,
            StepCompletionService completionService,
            VideoJobRepository jobRepository,
            VideoJobStepRepository stepRepository,
            DatabaseTimeService databaseTime,
            KidsKlubProperties properties,
            TaskScheduler taskScheduler,
            ApplicationEventPublisher events) {
        this.registry = registry;
        this.completionService = completionService;
        this.jobRepository = jobRepository;
        this.stepRepository = stepRepository;
        this.databaseTime = databaseTime;
        this.properties = properties;
        this.taskScheduler = taskScheduler;
        this.events = events;
    }

    public void submit(StepClaimer.ClaimedStep claimed, Runnable onComplete) {
        long stepId = claimed.step().getId();
        Future<?> existing = running.putIfAbsent(
                stepId,
                timeouts.submit(() -> runStep(claimed, onComplete)));
        if (existing != null) {
            onComplete.run();
        }
    }

    private void runStep(StepClaimer.ClaimedStep claimed, Runnable onComplete) {
        VideoJobStep step = claimed.step();
        String owner = claimed.leaseOwner();
        try {
            MDC.put("jobId", String.valueOf(step.getJob().getId()));
            MDC.put("stepId", String.valueOf(step.getId()));
            MDC.put("stepType", step.getStepType().name());
            Instant started = databaseTime.now();
            markJobRunning(step);
            JobStepHandler handler = registry.handler(step.getStepType());
            Path scratch = Path.of(properties.worker().scratchDir(), "job-" + step.getJob().getId());
            try (LeaseHeartbeat heartbeat =
                    new LeaseHeartbeat(stepRepository, databaseTime, properties, taskScheduler, step.getId(), owner, step.getAttempt())) {
                DefaultJobStepContext ctx =
                        new DefaultJobStepContext(
                                step.getJob(),
                                step,
                                owner,
                                scratch,
                                percent -> reportProgress(step.getId(), owner, step.getAttempt(), percent),
                                () -> isCancelled(step.getJob()));
                StepResult result = invokeWithTimeout(handler, ctx);
                if (heartbeat.leaseLost() || isCancelled(step.getJob())) {
                    if (isCancelled(step.getJob())) {
                        completionService.markCancelled(
                                step.getId(), owner, step.getAttempt(), databaseTime.now(), "Cancelled");
                    } else {
                        log.warn("LEASE_LOST stepId={} — discarding handler output", step.getId());
                    }
                    return;
                }
                if (result.outcome() == StepResult.Outcome.DEFERRED) {
                    completionService.complete(new StepCompletionRequest(
                            step.getId(),
                            owner,
                            step.getAttempt(),
                            result,
                            started,
                            null,
                            null,
                            true));
                } else {
                    completionService.complete(new StepCompletionRequest(
                            step.getId(),
                            owner,
                            step.getAttempt(),
                            result,
                            databaseTime.now(),
                            null,
                            null,
                            false));
                }
            }
        } catch (QuotaExceededException quota) {
            completionService.deferQuota(
                    step.getId(),
                    owner,
                    step.getAttempt(),
                    quota.retryAfter(),
                    quota.getMessage(),
                    databaseTime.now());
        } catch (ProcessTimeoutException timeout) {
            fail(step, owner, timeout.getMessage(), true);
        } catch (ExternalServiceException external) {
            fail(step, owner, external.getMessage(), external.retryable());
        } catch (Exception ex) {
            fail(step, owner, ex.getMessage(), false);
        } finally {
            running.remove(step.getId());
            MDC.clear();
            onComplete.run();
            events.publishEvent(new StepFinishedEvent());
        }
    }

    private StepResult invokeWithTimeout(JobStepHandler handler, JobStepContext ctx) throws Exception {
        Duration timeout = properties.job().defaultStepTimeout();
        Callable<StepResult> task = () -> handler.execute(ctx);
        Future<StepResult> future = timeouts.submit(task);
        try {
            return future.get(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof Exception e) {
                throw e;
            }
            throw ex;
        } catch (java.util.concurrent.TimeoutException ex) {
            future.cancel(true);
            throw new ProcessTimeoutException("Step timed out after " + timeout);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ProcessTimeoutException("Step interrupted");
        }
    }

    private void fail(VideoJobStep step, String owner, String message, boolean retryable) {
        completionService.failStep(step.getId(), owner, step.getAttempt(), message, retryable, databaseTime.now());
    }

    private void reportProgress(long stepId, String owner, int attempt, int percent) {
        stepRepository.progressFence(stepId, owner, attempt, Math.min(100, Math.max(0, percent)));
    }

    private void markJobRunning(VideoJobStep step) {
        VideoJob job = jobRepository.findById(step.getJob().getId()).orElseThrow();
        if (job.getStatus() == com.kidsklub.job.domain.JobStatus.QUEUED) {
            job.setStatus(com.kidsklub.job.domain.JobStatus.RUNNING);
            job.setStartedAt(databaseTime.now());
            job.setCurrentStepType(step.getStepType());
            jobRepository.save(job);
        }
    }

    private boolean isCancelled(VideoJob job) {
        VideoJob fresh = jobRepository.findById(job.getId()).orElse(job);
        return fresh.isCancelRequested();
    }
}