package com.kidsklub.calendar.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kidsklub.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;

class ScheduleStatusMachineTest {

    @Test
    void allowsPendingToUploading() {
        assertThatCode(() -> ScheduleStatusMachine.assertTransition(ScheduleStatus.PENDING, ScheduleStatus.UPLOADING))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPublishedToPending() {
        assertThatThrownBy(() -> ScheduleStatusMachine.assertTransition(ScheduleStatus.PUBLISHED, ScheduleStatus.PENDING))
                .isInstanceOf(ConflictException.class);
    }
}