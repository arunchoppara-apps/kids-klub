package com.kidsklub.job.service;

import com.kidsklub.job.api.StepResult;
import java.time.Instant;

public record StepCompletionRequest(
        long stepId,
        String leaseOwner,
        int attempt,
        StepResult result,
        Instant finishedAt,
        String failureReason,
        Boolean failureRetryable,
        boolean revertAttempt) {}