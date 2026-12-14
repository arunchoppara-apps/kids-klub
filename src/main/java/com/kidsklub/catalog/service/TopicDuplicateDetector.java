package com.kidsklub.catalog.service;

import com.kidsklub.catalog.domain.ArtTopic;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import com.kidsklub.shared.text.SimilarityScorer;
import com.kidsklub.shared.text.TextNormalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class TopicDuplicateDetector {

    public static final double SIMILARITY_WARNING_THRESHOLD = 0.85;

    private final ArtTopicRepository topics;

    public TopicDuplicateDetector(ArtTopicRepository topics) {
        this.topics = topics;
    }

    public Optional<ArtTopic> findExact(Long categoryId, String title, UUID excludingPublicId) {
        String key = TextNormalizer.topicKey(title);
        if (key.isBlank()) {
            return Optional.empty();
        }
        return topics.findByCategoryIdAndNormalizedKey(categoryId, key)
                .filter(t -> excludingPublicId == null || !t.getPublicId().equals(excludingPublicId));
    }

    public Optional<SimilarMatch> findSimilar(
            Long categoryId, String title, UUID excludingPublicId) {
        String key = TextNormalizer.topicKey(title);
        if (key.isBlank()) {
            return Optional.empty();
        }
        if (findExact(categoryId, title, excludingPublicId).isPresent()) {
            return Optional.empty();
        }
        List<ArtTopic> peers = topics.findByCategoryId(categoryId);
        return peers.stream()
                .filter(t -> excludingPublicId == null || !t.getPublicId().equals(excludingPublicId))
                .map(t -> new Scored(t, SimilarityScorer.similarity(key, t.getNormalizedKey())))
                .filter(s -> s.score() >= SIMILARITY_WARNING_THRESHOLD)
                .max(Comparator.comparingDouble(Scored::score))
                .map(s -> new SimilarMatch(s.topic().getPublicId(), s.topic().getTitle(), s.score()));
    }

    public record SimilarMatch(UUID publicId, String title, double score) {}

    private record Scored(ArtTopic topic, double score) {}
}