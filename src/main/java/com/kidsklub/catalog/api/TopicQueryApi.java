package com.kidsklub.catalog.api;

import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TopicQueryApi {

    Page<TopicSummaryDto> searchTopics(
            UUID categoryPublicId,
            TopicStatus status,
            Difficulty difficulty,
            AgeGroup ageGroup,
            String titlePrefix,
            Pageable pageable);

    Optional<TopicDto> findTopic(UUID publicId);

    Optional<TopicProductionRef> productionRef(UUID publicId);

    DashboardTopicStatsDto topicStats();
}