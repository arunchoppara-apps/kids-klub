package com.kidsklub.integration.job;

import com.kidsklub.job.api.JobStepContext;
import com.kidsklub.job.api.JobStepHandler;
import com.kidsklub.job.api.StepResult;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.shared.exception.ExternalServiceException;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
public class TestScriptHandler implements JobStepHandler {

    private final AtomicInteger attempts = new AtomicInteger();
    private volatile int failUntilAttempt = 0;
    private volatile boolean deferredOnce;
    private volatile boolean hang;

    public void failUntilAttempt(int attempts) {
        this.failUntilAttempt = attempts;
    }

    public void reset() {
        attempts.set(0);
        failUntilAttempt = 0;
        deferredOnce = false;
        hang = false;
    }

    public void deferOnceOnNextRun() {
        deferredOnce = true;
    }

    public int attempts() {
        return attempts.get();
    }

    @Override
    public JobStepType stepType() {
        return JobStepType.SCRIPT_GENERATION;
    }

    @Override
    public ResourceClass resourceClass() {
        return ResourceClass.LIGHT;
    }

    @Override
    public StepResult execute(JobStepContext ctx) throws Exception {
        int n = attempts.incrementAndGet();
        if (hang) {
            Thread.sleep(60_000);
        }
        if (deferredOnce) {
            deferredOnce = false;
            return StepResult.deferred(Instant.now().plusSeconds(2), "defer test");
        }
        if (n <= failUntilAttempt) {
            throw new ExternalServiceException("transient failure " + n, true);
        }
        return StepResult.succeeded("test-script");
    }
}