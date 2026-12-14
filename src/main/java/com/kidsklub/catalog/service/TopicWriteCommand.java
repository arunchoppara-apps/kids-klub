package com.kidsklub.catalog.service;

import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import java.util.List;
import java.util.UUID;

public record TopicWriteCommand(
        String title,
        UUID categoryPublicId,
        String description,
        Difficulty difficulty,
        AgeGroup ageGroup,
        TopicStatus status,
        String notes,
        List<String> keywords,
        boolean confirmSimilar) {}