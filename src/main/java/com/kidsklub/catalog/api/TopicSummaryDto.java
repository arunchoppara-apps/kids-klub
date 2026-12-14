package com.kidsklub.catalog.api;

import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import java.util.UUID;

public record TopicSummaryDto(
        UUID publicId,
        String title,
        String categoryName,
        TopicStatus status,
        Difficulty difficulty,
        AgeGroup ageGroup) {}