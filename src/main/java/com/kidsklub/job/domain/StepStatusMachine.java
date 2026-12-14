package com.kidsklub.job.domain;

import com.kidsklub.shared.domain.StateTransitionTable;

public final class StepStatusMachine {

    private static final StateTransitionTable<StepStatus> TABLE =
            StateTransitionTable.<StepStatus>builder(StepStatus.class)
                    .allow(StepStatus.PENDING, StepStatus.READY, StepStatus.CANCELLED)
                    .allow(StepStatus.READY, StepStatus.RUNNING, StepStatus.CANCELLED)
                    .allow(StepStatus.RUNNING, StepStatus.SUCCEEDED, StepStatus.SKIPPED, StepStatus.AWAITING_INPUT,
                            StepStatus.READY, StepStatus.CANCELLED, StepStatus.FAILED)
                    .allow(StepStatus.AWAITING_INPUT, StepStatus.SUCCEEDED)
                    .allow(StepStatus.FAILED, StepStatus.READY)
                    .build();

    private StepStatusMachine() {}

    public static void assertTransition(StepStatus from, StepStatus to) {
        TABLE.assertTransition(from, to);
    }
}