package com.kidsklub.catalog.service;

import com.kidsklub.catalog.api.TopicDto;
import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.domain.ArtTopic;
import com.kidsklub.catalog.domain.TopicKeyword;
import com.kidsklub.catalog.domain.TopicSource;
import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.repository.ArtCategoryRepository;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import com.kidsklub.shared.audit.AuditApi;
import com.kidsklub.shared.text.TextNormalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class TopicService {

    static final int MAX_KEYWORDS = 15;

    private final ArtTopicRepository topics;
    private final ArtCategoryRepository categories;
    private final TopicDuplicateDetector duplicateDetector;
    private final FranchiseBlocklist blocklist;
    private final AuditApi auditApi;
    private final Clock clock;

    public TopicService(
            ArtTopicRepository topics,
            ArtCategoryRepository categories,
            TopicDuplicateDetector duplicateDetector,
            FranchiseBlocklist blocklist,
            AuditApi auditApi,
            Clock clock) {
        this.topics = topics;
        this.categories = categories;
        this.duplicateDetector = duplicateDetector;
        this.blocklist = blocklist;
        this.auditApi = auditApi;
        this.clock = clock;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER','VIEWER')")
    @Transactional(readOnly = true)
    public TopicDto requireTopic(UUID publicId) {
        ArtTopic topic =
                topics.findByPublicId(publicId).orElseThrow(() -> new IllegalArgumentException("Topic not found"));
        return CatalogMappers.toDetail(topic);
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public TopicDto create(TopicWriteCommand command, String actorUsername) {
        ArtCategory category = requireCategoryEntity(command.categoryPublicId());
        assertWritable(command);
        try {
            return persistNew(topicFromCommand(new ArtTopic(), category, command), actorUsername);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalArgumentException("A topic with the same normalised title already exists in this category");
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public TopicDto update(UUID publicId, TopicWriteCommand command, String actorUsername) {
        ArtTopic topic =
                topics.findByPublicId(publicId).orElseThrow(() -> new IllegalArgumentException("Topic not found"));
        ArtCategory category = requireCategoryEntity(command.categoryPublicId());
        assertWritable(command);
        TopicStatus previousStatus = topic.getStatus();
        topicFromCommand(topic, category, command);
        if (topic.getStatus() != previousStatus) {
            TopicStatusPolicy.assertCanTransition(previousStatus, topic.getStatus());
            auditApi.topicStatusChanged(
                    actorUsername,
                    topic.getPublicId(),
                    topic.getTitle(),
                    previousStatus.name(),
                    topic.getStatus().name());
        }
        try {
            topics.save(topic);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalArgumentException("A topic with the same normalised title already exists in this category");
        }
        auditApi.topicUpdated(actorUsername, topic.getPublicId(), topic.getTitle());
        return CatalogMappers.toDetail(topic);
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void archive(UUID publicId, String actorUsername) {
        ArtTopic topic =
                topics.findByPublicId(publicId).orElseThrow(() -> new IllegalArgumentException("Topic not found"));
        TopicStatusPolicy.assertCanTransition(topic.getStatus(), TopicStatus.ARCHIVED);
        TopicStatus from = topic.getStatus();
        topic.setStatus(TopicStatus.ARCHIVED);
        auditApi.topicStatusChanged(
                actorUsername, topic.getPublicId(), topic.getTitle(), from.name(), TopicStatus.ARCHIVED.name());
        auditApi.topicArchived(actorUsername, topic.getPublicId(), topic.getTitle());
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void transitionStatus(UUID publicId, TopicStatus toStatus, String actorUsername) {
        ArtTopic topic =
                topics.findByPublicId(publicId).orElseThrow(() -> new IllegalArgumentException("Topic not found"));
        TopicStatus from = topic.getStatus();
        TopicStatusPolicy.assertCanTransition(from, toStatus);
        topic.setStatus(toStatus);
        auditApi.topicStatusChanged(
                actorUsername, topic.getPublicId(), topic.getTitle(), from.name(), toStatus.name());
        if (toStatus == TopicStatus.ARCHIVED) {
            auditApi.topicArchived(actorUsername, topic.getPublicId(), topic.getTitle());
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void markInProduction(UUID publicId, String actorUsername) {
        transitionStatus(publicId, TopicStatus.IN_PRODUCTION, actorUsername);
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void markProduced(UUID publicId, String actorUsername) {
        ArtTopic topic =
                topics.findByPublicId(publicId).orElseThrow(() -> new IllegalArgumentException("Topic not found"));
        TopicStatus from = topic.getStatus();
        TopicStatusPolicy.assertCanTransition(from, TopicStatus.PRODUCED);
        topic.setStatus(TopicStatus.PRODUCED);
        topic.setLastProducedAt(clock.instant());
        auditApi.topicStatusChanged(
                actorUsername, topic.getPublicId(), topic.getTitle(), from.name(), TopicStatus.PRODUCED.name());
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void markPublished(UUID publicId, String actorUsername) {
        transitionStatus(publicId, TopicStatus.PUBLISHED, actorUsername);
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void incrementProductionCount(UUID publicId, String actorUsername) {
        ArtTopic topic =
                topics.findByPublicId(publicId).orElseThrow(() -> new IllegalArgumentException("Topic not found"));
        topic.setProductionCount(topic.getProductionCount() + 1);
        topic.setLastProducedAt(clock.instant());
        auditApi.topicUpdated(actorUsername, topic.getPublicId(), topic.getTitle());
    }

    private TopicDto persistNew(ArtTopic topic, String actorUsername) {
        topics.save(topic);
        auditApi.topicCreated(actorUsername, topic.getPublicId(), topic.getTitle());
        return CatalogMappers.toDetail(topic);
    }

    private ArtTopic topicFromCommand(ArtTopic topic, ArtCategory category, TopicWriteCommand command) {
        blocklist.assertAllowed(command.title(), command.description(), command.keywords());
        duplicateDetector
                .findExact(category.getId(), command.title(), topic.getPublicId())
                .ifPresent(
                        existing -> {
                            throw new IllegalArgumentException(
                                    "A topic with the same normalised title already exists: " + existing.getTitle());
                        });
        if (!command.confirmSimilar()) {
            duplicateDetector
                    .findSimilar(category.getId(), command.title(), topic.getPublicId())
                    .ifPresent(
                            match -> {
                                throw new TopicSimilarityException(
                                        match.publicId(), match.title(), match.score());
                            });
        }
        topic.setCategory(category);
        topic.setTitle(command.title().trim());
        String key = TextNormalizer.topicKey(command.title());
        if (key.isBlank()) {
            throw new IllegalArgumentException("Title normalises to an empty key");
        }
        topic.setNormalizedKey(key);
        topic.setDescription(command.description());
        topic.setDifficulty(command.difficulty());
        topic.setAgeGroup(command.ageGroup());
        if (command.status() != null) {
            if (topic.getId() == null) {
                topic.setStatus(command.status());
            } else {
                topic.setStatus(command.status());
            }
        } else if (topic.getStatus() == null) {
            topic.setStatus(TopicStatus.IDEA);
        }
        topic.setNotes(command.notes());
        if (topic.getSource() == null) {
            topic.setSource(TopicSource.MANUAL);
        }
        applyKeywords(topic, command.keywords());
        return topic;
    }

    private void assertWritable(TopicWriteCommand command) {
        if (!StringUtils.hasText(command.title())) {
            throw new IllegalArgumentException("Title is required");
        }
        if (command.categoryPublicId() == null) {
            throw new IllegalArgumentException("Category is required");
        }
        if (command.difficulty() == null || command.ageGroup() == null) {
            throw new IllegalArgumentException("Difficulty and age group are required");
        }
    }

    private ArtCategory requireCategoryEntity(UUID categoryPublicId) {
        return categories
                .findByPublicId(categoryPublicId)
                .orElseThrow(() -> new IllegalArgumentException("Category not found"));
    }

    private void applyKeywords(ArtTopic topic, List<String> rawKeywords) {
        if (rawKeywords == null) {
            return;
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : rawKeywords) {
            if (!StringUtils.hasText(raw)) {
                continue;
            }
            String kw = TextNormalizer.keyword(raw);
            if (!kw.isBlank()) {
                normalized.add(kw);
            }
        }
        if (normalized.size() > MAX_KEYWORDS) {
            throw new IllegalArgumentException("At most " + MAX_KEYWORDS + " keywords allowed");
        }
        topic.getKeywords().clear();
        for (String kw : normalized) {
            TopicKeyword link = new TopicKeyword();
            link.setTopic(topic);
            link.setKeyword(kw);
            topic.getKeywords().add(link);
        }
    }
}