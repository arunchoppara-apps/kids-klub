package com.kidsklub.catalog.api;

import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicSource;
import com.kidsklub.catalog.domain.TopicStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TopicDto(
        UUID publicId,
        UUID categoryPublicId,
        String categoryName,
        String title,
        String normalizedKey,
        String description,
        Difficulty difficulty,
        AgeGroup ageGroup,
        TopicStatus status,
        TopicSource source,
        String notes,
        int productionCount,
        Instant lastProducedAt,
        List<String> keywords) {}