package com.kidsklub.job.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kidsklub.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;

class JobStatusMachineTest {

    @Test
    void allowsQueuedToRunning() {
        assertThatCode(() -> JobStatusMachine.assertTransition(JobStatus.QUEUED, JobStatus.RUNNING))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsSucceededToQueued() {
        assertThatThrownBy(() -> JobStatusMachine.assertTransition(JobStatus.SUCCEEDED, JobStatus.QUEUED))
                .isInstanceOf(ConflictException.class);
    }
}