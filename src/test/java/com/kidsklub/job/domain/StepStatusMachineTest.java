package com.kidsklub.job.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kidsklub.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;

class StepStatusMachineTest {

    @Test
    void allowsReadyToRunning() {
        assertThatCode(() -> StepStatusMachine.assertTransition(StepStatus.READY, StepStatus.RUNNING))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPendingToSucceeded() {
        assertThatThrownBy(() -> StepStatusMachine.assertTransition(StepStatus.PENDING, StepStatus.SUCCEEDED))
                .isInstanceOf(ConflictException.class);
    }
}