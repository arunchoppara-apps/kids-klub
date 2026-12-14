package com.kidsklub.calendar.domain;

import com.kidsklub.shared.domain.StateTransitionTable;

public final class ScheduleStatusMachine {

    private static final StateTransitionTable<ScheduleStatus> TABLE =
            StateTransitionTable.<ScheduleStatus>builder(ScheduleStatus.class)
                    .allow(ScheduleStatus.PENDING, ScheduleStatus.UPLOADING, ScheduleStatus.MISSED,
                            ScheduleStatus.CANCELLED)
                    .allow(ScheduleStatus.UPLOADING, ScheduleStatus.SCHEDULED_ON_YOUTUBE, ScheduleStatus.FAILED,
                            ScheduleStatus.MISSED)
                    .allow(ScheduleStatus.SCHEDULED_ON_YOUTUBE, ScheduleStatus.PUBLISHED, ScheduleStatus.CANCELLED)
                    .allow(ScheduleStatus.FAILED, ScheduleStatus.PENDING)
                    .build();

    private ScheduleStatusMachine() {}

    public static void assertTransition(ScheduleStatus from, ScheduleStatus to) {
        TABLE.assertTransition(from, to);
    }
}