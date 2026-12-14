package com.kidsklub.job.api;

import java.time.Instant;
import java.util.Map;

public record StepResult(Outcome outcome, String message, Map<String, String> outputs, Instant notBefore) {

    public enum Outcome {
        SUCCEEDED,
        AWAITING_INPUT,
        SKIPPED,
        DEFERRED
    }

    public static StepResult succeeded(String message) {
        return new StepResult(Outcome.SUCCEEDED, message, Map.of(), null);
    }

    public static StepResult skipped(String message) {
        return new StepResult(Outcome.SKIPPED, message, Map.of(), null);
    }

    public static StepResult deferred(Instant notBefore, String reason) {
        return new StepResult(Outcome.DEFERRED, reason, Map.of(), notBefore);
    }

    public static StepResult awaitingInput(String message) {
        return new StepResult(Outcome.AWAITING_INPUT, message, Map.of(), null);
    }
}