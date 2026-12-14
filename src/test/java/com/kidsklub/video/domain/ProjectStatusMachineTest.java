package com.kidsklub.video.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kidsklub.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;

class ProjectStatusMachineTest {

    @Test
    void allowsDocumentedTransitions() {
        assertThatCode(() -> ProjectStatusMachine.assertTransition(ProjectStatus.DRAFT, ProjectStatus.IN_PRODUCTION))
                .doesNotThrowAnyException();
        assertThatCode(() -> ProjectStatusMachine.assertTransition(ProjectStatus.APPROVED, ProjectStatus.PUBLISHING))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsIllegalTransition() {
        assertThatThrownBy(() -> ProjectStatusMachine.assertTransition(ProjectStatus.DRAFT, ProjectStatus.PUBLISHED))
                .isInstanceOf(ConflictException.class);
    }
}