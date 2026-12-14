package com.kidsklub.job.domain;

import com.kidsklub.shared.domain.StateTransitionTable;

public final class JobStatusMachine {

    private static final StateTransitionTable<JobStatus> TABLE = StateTransitionTable.<JobStatus>builder(JobStatus.class)
            .allow(JobStatus.QUEUED, JobStatus.RUNNING, JobStatus.CANCELLED)
            .allow(JobStatus.RUNNING, JobStatus.AWAITING_INPUT, JobStatus.SUCCEEDED, JobStatus.FAILED,
                    JobStatus.CANCELLING)
            .allow(JobStatus.AWAITING_INPUT, JobStatus.RUNNING)
            .allow(JobStatus.CANCELLING, JobStatus.CANCELLED)
            .allow(JobStatus.FAILED, JobStatus.RUNNING)
            .build();

    private JobStatusMachine() {}

    public static void assertTransition(JobStatus from, JobStatus to) {
        TABLE.assertTransition(from, to);
    }
}