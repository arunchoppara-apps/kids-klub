package com.kidsklub.job.domain;

public enum JobStatus {
    QUEUED,
    RUNNING,
    AWAITING_INPUT,
    SUCCEEDED,
    FAILED,
    CANCELLING,
    CANCELLED
}