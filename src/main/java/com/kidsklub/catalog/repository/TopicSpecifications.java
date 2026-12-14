package com.kidsklub.catalog.repository;

import com.kidsklub.catalog.domain.AgeGroup;
import com.kidsklub.catalog.domain.ArtTopic;
import com.kidsklub.catalog.domain.Difficulty;
import com.kidsklub.catalog.domain.TopicStatus;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public final class TopicSpecifications {

    private TopicSpecifications() {}

    public static Specification<ArtTopic> filtered(
            Collection<Long> categoryIds,
            TopicStatus status,
            Difficulty difficulty,
            AgeGroup ageGroup,
            String titlePrefix) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (categoryIds != null && !categoryIds.isEmpty()) {
                predicates.add(root.get("category").get("id").in(categoryIds));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (difficulty != null) {
                predicates.add(cb.equal(root.get("difficulty"), difficulty));
            }
            if (ageGroup != null) {
                predicates.add(cb.equal(root.get("ageGroup"), ageGroup));
            }
            if (StringUtils.hasText(titlePrefix)) {
                String pattern = titlePrefix.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("title")), pattern));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}