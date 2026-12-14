package com.kidsklub.catalog.repository;

import com.kidsklub.catalog.domain.ArtTopic;
import com.kidsklub.catalog.domain.TopicStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArtTopicRepository
        extends JpaRepository<ArtTopic, Long>, JpaSpecificationExecutor<ArtTopic> {

    Optional<ArtTopic> findByCategoryIdAndNormalizedKey(Long categoryId, String normalizedKey);

    Optional<ArtTopic> findByPublicId(UUID publicId);

    Page<ArtTopic> findByCategoryIdAndStatus(Long categoryId, TopicStatus status, Pageable pageable);

    long countByCategoryId(Long categoryId);

    List<ArtTopic> findByCategoryId(Long categoryId);

    @Query("SELECT t.status AS status, COUNT(t) AS cnt FROM ArtTopic t GROUP BY t.status")
    List<TopicStatusCount> countGroupByStatus();

    interface TopicStatusCount {
        TopicStatus getStatus();

        long getCnt();
    }
}