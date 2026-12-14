package com.kidsklub.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kidsklub.catalog.domain.TopicStatus;
import org.junit.jupiter.api.Test;

class TopicStatusPolicyTest {

    @Test
    void allowsIdeaReadyRoundTrip() {
        TopicStatusPolicy.assertCanTransition(TopicStatus.IDEA, TopicStatus.READY);
        TopicStatusPolicy.assertCanTransition(TopicStatus.READY, TopicStatus.IDEA);
    }

    @Test
    void blocksArchiveFromInProduction() {
        assertThatThrownBy(() -> TopicStatusPolicy.assertCanTransition(TopicStatus.IN_PRODUCTION, TopicStatus.ARCHIVED))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void allowsArchiveFromIdea() {
        assertThat(TopicStatusPolicy.canTransitionTo(TopicStatus.IDEA, TopicStatus.ARCHIVED)).isTrue();
    }
}