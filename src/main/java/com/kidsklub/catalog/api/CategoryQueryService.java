package com.kidsklub.catalog.api;

import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.repository.ArtCategoryRepository;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import com.kidsklub.catalog.service.CatalogMappers;
import com.kidsklub.catalog.service.CategoryHierarchy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryQueryService implements CategoryQueryApi {

    private final ArtCategoryRepository categories;
    private final ArtTopicRepository topics;
    private final CategoryHierarchy hierarchy;

    public CategoryQueryService(
            ArtCategoryRepository categories,
            ArtTopicRepository topics,
            CategoryHierarchy hierarchy) {
        this.categories = categories;
        this.topics = topics;
        this.hierarchy = hierarchy;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryTreeNodeDto> categoryTree(boolean activeOnly) {
        List<ArtCategory> all = categories.findAll();
        Map<Long, List<ArtCategory>> byParent = new HashMap<>();
        List<ArtCategory> roots = new ArrayList<>();
        for (ArtCategory c : all) {
            if (activeOnly && !c.isActive()) {
                continue;
            }
            if (c.getParent() == null) {
                roots.add(c);
            } else if (!activeOnly || c.getParent().isActive()) {
                byParent.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>()).add(c);
            }
        }
        roots.sort((a, b) -> Integer.compare(a.getDisplayOrder(), b.getDisplayOrder()));
        List<CategoryTreeNodeDto> result = new ArrayList<>();
        for (ArtCategory root : roots) {
            result.add(toNode(root, byParent, 1, activeOnly));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryDto> flatCategories(boolean activeOnly) {
        return categories.findAll().stream()
                .filter(c -> !activeOnly || c.isActive())
                .sorted((a, b) -> Integer.compare(a.getDisplayOrder(), b.getDisplayOrder()))
                .map(
                        c ->
                                CatalogMappers.toDto(
                                        c,
                                        hierarchy.depthOf(c),
                                        categories.countByParentId(c.getId()),
                                        topics.countByCategoryId(c.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CategoryDto> findCategory(UUID publicId) {
        return categories.findByPublicId(publicId).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public long countCategories(boolean activeOnly) {
        return activeOnly ? categories.countActiveCategories() : categories.countAllCategories();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> resolveCategorySubtreeIds(UUID categoryPublicId) {
        ArtCategory root =
                categories
                        .findByPublicId(categoryPublicId)
                        .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        return hierarchy.subtreeCategoryIds(root.getId());
    }

    private CategoryDto toDto(ArtCategory category) {
        return CatalogMappers.toDto(
                category,
                hierarchy.depthOf(category),
                categories.countByParentId(category.getId()),
                topics.countByCategoryId(category.getId()));
    }

    private CategoryTreeNodeDto toNode(
            ArtCategory category,
            Map<Long, List<ArtCategory>> byParent,
            int depth,
            boolean activeOnly) {
        List<ArtCategory> children = new ArrayList<>(byParent.getOrDefault(category.getId(), List.of()));
        children.sort((a, b) -> Integer.compare(a.getDisplayOrder(), b.getDisplayOrder()));
        List<CategoryTreeNodeDto> childNodes = new ArrayList<>();
        for (ArtCategory child : children) {
            if (activeOnly && !child.isActive()) {
                continue;
            }
            childNodes.add(toNode(child, byParent, depth + 1, activeOnly));
        }
        return new CategoryTreeNodeDto(
                category.getPublicId(),
                category.getName(),
                category.getSlug(),
                category.isActive(),
                depth,
                topics.countByCategoryId(category.getId()),
                !childNodes.isEmpty(),
                childNodes);
    }
}