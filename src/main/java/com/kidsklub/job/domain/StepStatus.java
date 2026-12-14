package com.kidsklub.job.domain;

public enum StepStatus {
    PENDING,
    READY,
    RUNNING,
    AWAITING_INPUT,
    SUCCEEDED,
    SKIPPED,
    FAILED,
    CANCELLED
}