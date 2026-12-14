package com.kidsklub.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.domain.ArtTopic;
import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicSource;
import com.kidsklub.catalog.domain.TopicStatus;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TopicDuplicateDetectorTest {

    @Mock
    private ArtTopicRepository topics;

    @InjectMocks
    private TopicDuplicateDetector detector;

    @Test
    void findsExactByNormalisedKey() {
        ArtCategory cat = category(1L);
        ArtTopic existing = topic(cat, "cute elephant", "Cute Elephant");
        when(topics.findByCategoryIdAndNormalizedKey(1L, "cute elephant"))
                .thenReturn(Optional.of(existing));
        assertThat(detector.findExact(1L, "How to Draw a Cute Elephant!", null)).isPresent();
    }

    @Test
    void warnsOnHighSimilarity() {
        ArtCategory cat = category(1L);
        ArtTopic peer = topic(cat, "happy puppy dog", "Happy Puppy Dog");
        when(topics.findByCategoryIdAndNormalizedKey(1L, "happy pup dog drawing"))
                .thenReturn(Optional.empty());
        when(topics.findByCategoryId(1L)).thenReturn(List.of(peer));
        Optional<TopicDuplicateDetector.SimilarMatch> match =
                detector.findSimilar(1L, "Happy Pup Dog Drawing", null);
        assertThat(match).isPresent();
        assertThat(match.get().score()).isGreaterThanOrEqualTo(0.85);
    }

    private static ArtCategory category(long id) {
        ArtCategory c = new ArtCategory();
        c.setId(id);
        c.setPublicId(UUID.randomUUID());
        c.setName("Animals");
        c.setSlug("animals");
        return c;
    }

    private static ArtTopic topic(ArtCategory cat, String key, String title) {
        ArtTopic t = new ArtTopic();
        t.setPublicId(UUID.randomUUID());
        t.setCategory(cat);
        t.setNormalizedKey(key);
        t.setTitle(title);
        t.setDifficulty(Difficulty.EASY);
        t.setAgeGroup(AgeGroup.AGE_3_5);
        t.setStatus(TopicStatus.IDEA);
        t.setSource(TopicSource.MANUAL);
        return t;
    }
}