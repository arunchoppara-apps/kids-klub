package com.kidsklub.catalog.api;

import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import com.kidsklub.catalog.repository.TopicSpecifications;
import com.kidsklub.catalog.service.CatalogMappers;
import com.kidsklub.catalog.service.TopicService;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TopicQueryService implements TopicQueryApi {

    private final ArtTopicRepository topics;
    private final CategoryQueryApi categoryQuery;
    private final TopicService topicService;

    public TopicQueryService(
            ArtTopicRepository topics, CategoryQueryApi categoryQuery, TopicService topicService) {
        this.topics = topics;
        this.categoryQuery = categoryQuery;
        this.topicService = topicService;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TopicSummaryDto> searchTopics(
            UUID categoryPublicId,
            TopicStatus status,
            com.kidsklub.catalog.domain.Difficulty difficulty,
            com.kidsklub.catalog.domain.AgeGroup ageGroup,
            String titlePrefix,
            Pageable pageable) {
        List<Long> categoryIds = null;
        if (categoryPublicId != null) {
            categoryIds = categoryQuery.resolveCategorySubtreeIds(categoryPublicId);
        }
        var spec =
                TopicSpecifications.filtered(categoryIds, status, difficulty, ageGroup, titlePrefix);
        return topics.findAll(spec, pageable).map(CatalogMappers::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TopicDto> findTopic(UUID publicId) {
        try {
            return Optional.of(topicService.requireTopic(publicId));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TopicProductionRef> productionRef(UUID publicId) {
        return topics.findByPublicId(publicId)
                .map(t -> new TopicProductionRef(
                        t.getId(), t.getCategory().getId(), t.getTitle(), t.getPublicId()));
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardTopicStatsDto topicStats() {
        Map<TopicStatus, Long> byStatus = new EnumMap<>(TopicStatus.class);
        for (TopicStatus status : TopicStatus.values()) {
            byStatus.put(status, 0L);
        }
        long total = 0;
        for (ArtTopicRepository.TopicStatusCount row : topics.countGroupByStatus()) {
            byStatus.put(row.getStatus(), row.getCnt());
            total += row.getCnt();
        }
        return new DashboardTopicStatsDto(total, Map.copyOf(byStatus));
    }
}