package com.kidsklub.video.domain;

import com.kidsklub.shared.domain.StateTransitionTable;

public final class ProjectStatusMachine {

    private static final StateTransitionTable<ProjectStatus> TABLE = StateTransitionTable.<ProjectStatus>builder(
                    ProjectStatus.class)
            .allow(ProjectStatus.DRAFT, ProjectStatus.IN_PRODUCTION, ProjectStatus.ARCHIVED)
            .allow(ProjectStatus.IN_PRODUCTION, ProjectStatus.AWAITING_INPUT, ProjectStatus.PRODUCTION_FAILED,
                    ProjectStatus.QC_FAILED, ProjectStatus.PENDING_APPROVAL)
            .allow(ProjectStatus.AWAITING_INPUT, ProjectStatus.IN_PRODUCTION)
            .allow(ProjectStatus.PRODUCTION_FAILED, ProjectStatus.IN_PRODUCTION)
            .allow(ProjectStatus.QC_FAILED, ProjectStatus.IN_PRODUCTION)
            .allow(ProjectStatus.PENDING_APPROVAL, ProjectStatus.APPROVED, ProjectStatus.REJECTED,
                    ProjectStatus.IN_PRODUCTION)
            .allow(ProjectStatus.REJECTED, ProjectStatus.IN_PRODUCTION, ProjectStatus.ARCHIVED)
            .allow(ProjectStatus.APPROVED, ProjectStatus.SCHEDULED, ProjectStatus.PUBLISHING, ProjectStatus.PUBLISHED,
                    ProjectStatus.PENDING_APPROVAL)
            .allow(ProjectStatus.SCHEDULED, ProjectStatus.APPROVED, ProjectStatus.PUBLISHING)
            .allow(ProjectStatus.PUBLISHING, ProjectStatus.PUBLISHED, ProjectStatus.PUBLISH_FAILED)
            .allow(ProjectStatus.PUBLISH_FAILED, ProjectStatus.PUBLISHING)
            .allow(ProjectStatus.PUBLISHED, ProjectStatus.ARCHIVED)
            .build();

    private ProjectStatusMachine() {}

    public static void assertTransition(ProjectStatus from, ProjectStatus to) {
        TABLE.assertTransition(from, to);
    }
}