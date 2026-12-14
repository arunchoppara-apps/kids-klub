package com.kidsklub.catalog.service;

import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.repository.ArtCategoryRepository;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class CategoryHierarchy {

    static final int MAX_DEPTH = 3;

    private final ArtCategoryRepository categories;

    CategoryHierarchy(ArtCategoryRepository categories) {
        this.categories = categories;
    }

    public int depthOf(ArtCategory category) {
        int depth = 1;
        ArtCategory current = category.getParent();
        while (current != null) {
            depth++;
            current = current.getParent();
        }
        return depth;
    }

    void assertValidParent(ArtCategory category, ArtCategory parent) {
        if (parent == null) {
            return;
        }
        if (category.getId() != null && category.getId().equals(parent.getId())) {
            throw new IllegalArgumentException("Category cannot be its own parent");
        }
        if (isDescendant(parent, category.getId())) {
            throw new IllegalArgumentException("Cannot assign a descendant as parent (cycle)");
        }
        int parentDepth = depthOf(parent);
        if (parentDepth >= MAX_DEPTH) {
            throw new IllegalArgumentException("Parent is already at maximum depth (" + MAX_DEPTH + ")");
        }
        if (category.getId() != null && parentDepth + subtreeHeight(category) > MAX_DEPTH) {
            throw new IllegalArgumentException("Hierarchy would exceed maximum depth (" + MAX_DEPTH + ")");
        }
    }

    public List<Long> subtreeCategoryIds(Long rootId) {
        List<ArtCategory> all = categories.findAll();
        Map<Long, List<Long>> childrenByParent = new HashMap<>();
        for (ArtCategory c : all) {
            if (c.getParent() != null) {
                childrenByParent
                        .computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>())
                        .add(c.getId());
            }
        }
        List<Long> ids = new ArrayList<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        queue.add(rootId);
        while (!queue.isEmpty()) {
            Long id = queue.removeFirst();
            ids.add(id);
            for (Long childId : childrenByParent.getOrDefault(id, List.of())) {
                queue.addLast(childId);
            }
        }
        return ids;
    }

    Set<UUID> descendantPublicIds(UUID rootPublicId) {
        ArtCategory root =
                categories
                        .findByPublicId(rootPublicId)
                        .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        List<ArtCategory> all = categories.findAll();
        Map<Long, List<ArtCategory>> children = new HashMap<>();
        for (ArtCategory c : all) {
            if (c.getParent() != null) {
                children.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>()).add(c);
            }
        }
        Set<UUID> ids = new HashSet<>();
        ArrayDeque<ArtCategory> queue = new ArrayDeque<>();
        for (ArtCategory child : children.getOrDefault(root.getId(), List.of())) {
            queue.add(child);
        }
        while (!queue.isEmpty()) {
            ArtCategory c = queue.removeFirst();
            ids.add(c.getPublicId());
            queue.addAll(children.getOrDefault(c.getId(), List.of()));
        }
        return ids;
    }

    private int subtreeHeight(ArtCategory root) {
        List<ArtCategory> all = categories.findAll();
        Map<Long, List<ArtCategory>> children = new HashMap<>();
        for (ArtCategory c : all) {
            if (c.getParent() != null) {
                children.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>()).add(c);
            }
        }
        return 1 + maxChildHeight(children, root.getId());
    }

    private int maxChildHeight(Map<Long, List<ArtCategory>> children, Long id) {
        List<ArtCategory> kids = children.getOrDefault(id, List.of());
        if (kids.isEmpty()) {
            return 0;
        }
        int max = 0;
        for (ArtCategory child : kids) {
            max = Math.max(max, 1 + maxChildHeight(children, child.getId()));
        }
        return max;
    }

    private boolean isDescendant(ArtCategory candidateParent, Long categoryId) {
        if (categoryId == null) {
            return false;
        }
        ArtCategory current = candidateParent;
        while (current != null) {
            if (current.getId().equals(categoryId)) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }
}