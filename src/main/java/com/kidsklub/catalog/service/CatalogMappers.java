package com.kidsklub.catalog.service;

import com.kidsklub.catalog.api.CategoryDto;
import com.kidsklub.catalog.api.TopicDto;
import com.kidsklub.catalog.api.TopicSummaryDto;
import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.domain.ArtTopic;
import com.kidsklub.catalog.domain.TopicKeyword;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class CatalogMappers {

    private CatalogMappers() {}

    public static CategoryDto toDto(
            ArtCategory category, int depth, long childCount, long topicCount) {
        UUID parentPublicId =
                category.getParent() != null ? category.getParent().getPublicId() : null;
        return new CategoryDto(
                category.getPublicId(),
                parentPublicId,
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getContentType(),
                category.getPromptGuidance(),
                category.getIcon(),
                category.getDisplayOrder(),
                category.isActive(),
                depth,
                childCount,
                topicCount);
    }

    public static TopicSummaryDto toSummary(ArtTopic topic) {
        return new TopicSummaryDto(
                topic.getPublicId(),
                topic.getTitle(),
                topic.getCategory().getName(),
                topic.getStatus(),
                topic.getDifficulty(),
                topic.getAgeGroup());
    }

    public static TopicDto toDetail(ArtTopic topic) {
        List<String> keywords =
                topic.getKeywords().stream()
                        .map(TopicKeyword::getKeyword)
                        .sorted(Comparator.naturalOrder())
                        .toList();
        return new TopicDto(
                topic.getPublicId(),
                topic.getCategory().getPublicId(),
                topic.getCategory().getName(),
                topic.getTitle(),
                topic.getNormalizedKey(),
                topic.getDescription(),
                topic.getDifficulty(),
                topic.getAgeGroup(),
                topic.getStatus(),
                topic.getSource(),
                topic.getNotes(),
                topic.getProductionCount(),
                topic.getLastProducedAt(),
                keywords);
    }
}