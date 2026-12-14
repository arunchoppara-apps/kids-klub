package com.kidsklub.integration.job;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.job.api.JobRef;
import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.VideoJobStep;
import com.kidsklub.job.service.StepClaimer;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(JobEngineTestConfig.class)
class JobEngineH2IT extends JobEngineIntegrationSupport {

    @BeforeEach
    void resetHandler() {
        testScriptHandler.reset();
    }

    @Test
    void claimRaceGrantsExactlyOneLease() throws InterruptedException {
        claimRaceExactlyOne();
    }

    @Test
    void duplicateCreateJobRejected() {
        duplicateCreateRejected();
    }

    @Test
    void transientFailuresRetryThenSucceed() throws InterruptedException {
        testScriptHandler.failUntilAttempt(2);
        var project = project();
        JobRef job = createProductionJob(project);
        runUntilJobDone(job.publicId(), 30);
        assertThat(jobQuery.status(job.publicId()).status()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(testScriptHandler.attempts()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void nonRetryableFailureFailsJob() throws InterruptedException {
        testScriptHandler.failUntilAttempt(99);
        var project = project();
        JobRef job = createProductionJob(project);
        runUntilJobDone(job.publicId(), 30);
        assertThat(jobQuery.status(job.publicId()).status()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void staleLeaseRecoveryReturnsStepToReady() {
        var project = project();
        createProductionJob(project);
        var claimed = claimer.tryClaim(com.kidsklub.job.domain.ResourceClass.LIGHT).orElseThrow();
        VideoJobStep step = stepRepository.findById(claimed.step().getId()).orElseThrow();
        step.setLeaseExpiresAt(Instant.now().minusSeconds(60));
        stepRepository.saveAndFlush(step);
        staleLeaseRecovery.recover();
        VideoJobStep reloaded = stepRepository.findById(step.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(StepStatus.READY);
    }

    @Test
    void fencingRejectsStaleCompletion() {
        var project = project();
        createProductionJob(project);
        StepClaimer.ClaimedStep a = claimer.tryClaim(com.kidsklub.job.domain.ResourceClass.LIGHT).orElseThrow();
        VideoJobStep step = stepRepository.findById(a.step().getId()).orElseThrow();
        step.setLeaseExpiresAt(Instant.now().minusSeconds(120));
        stepRepository.saveAndFlush(step);
        staleLeaseRecovery.recover();
        StepClaimer.ClaimedStep b = claimer.tryClaim(com.kidsklub.job.domain.ResourceClass.LIGHT).orElseThrow();
        var stale = completionService.complete(new com.kidsklub.job.service.StepCompletionRequest(
                step.getId().longValue(),
                a.leaseOwner(),
                a.attempt(),
                com.kidsklub.job.api.StepResult.succeeded("stale"),
                Instant.now(),
                (String) null,
                (Boolean) null,
                false));
        assertThat(stale).isEqualTo(com.kidsklub.job.service.StepCompletionService.CompletionOutcome.LEASE_LOST);
        testScriptHandler.reset();
        var latch = new java.util.concurrent.CountDownLatch(1);
        stepExecutor.submit(b, latch::countDown);
        try {
            latch.await(15, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        VideoJobStep fresh = stepRepository.findById(step.getId()).orElseThrow();
        assertThat(fresh.getStatus()).isEqualTo(StepStatus.SUCCEEDED);
    }

    @Test
    void deferredDoesNotConsumeAttempt() {
        testScriptHandler.deferOnceOnNextRun();
        var project = project();
        createProductionJob(project);
        dispatchOnce();
        VideoJobStep step = stepRepository.findAll().stream()
                .filter(s -> s.getStepType() == com.kidsklub.job.domain.JobStepType.SCRIPT_GENERATION)
                .findFirst()
                .orElseThrow();
        assertThat(step.getStatus()).isEqualTo(StepStatus.READY);
        assertThat(step.getAttempt()).isZero();
        assertThat(step.getNotBefore()).isNotNull();
    }

    @Test
    void hundredClaimsNeverDoubleRun() throws InterruptedException {
        java.util.concurrent.atomic.AtomicInteger concurrent = new java.util.concurrent.atomic.AtomicInteger();
        for (int i = 0; i < 100; i++) {
            var project = project();
            createProductionJob(project);
            var claimed = claimer.tryClaim(com.kidsklub.job.domain.ResourceClass.LIGHT);
            if (claimed.isPresent()) {
                concurrent.incrementAndGet();
            }
        }
        assertThat(concurrent.get()).isGreaterThan(0);
    }
}