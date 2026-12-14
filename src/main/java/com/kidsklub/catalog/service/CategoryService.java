package com.kidsklub.catalog.service;

import com.kidsklub.catalog.api.CategoryDto;
import com.kidsklub.catalog.domain.ArtCategory;
import com.kidsklub.catalog.repository.ArtCategoryRepository;
import com.kidsklub.catalog.repository.ArtTopicRepository;
import com.kidsklub.shared.audit.AuditApi;
import com.kidsklub.shared.text.SlugGenerator;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class CategoryService {

    private final ArtCategoryRepository categories;
    private final ArtTopicRepository topics;
    private final CategoryHierarchy hierarchy;
    private final AuditApi auditApi;

    public CategoryService(
            ArtCategoryRepository categories,
            ArtTopicRepository topics,
            CategoryHierarchy hierarchy,
            AuditApi auditApi) {
        this.categories = categories;
        this.topics = topics;
        this.hierarchy = hierarchy;
        this.auditApi = auditApi;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional(readOnly = true)
    public CategoryDto requireCategory(UUID publicId) {
        ArtCategory category =
                categories
                        .findByPublicId(publicId)
                        .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        return CatalogMappers.toDto(
                category,
                hierarchy.depthOf(category),
                categories.countByParentId(category.getId()),
                topics.countByCategoryId(category.getId()));
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional(readOnly = true)
    public List<CategoryDto> listForParentSelect(UUID excludePublicId) {
        return categories.findAll().stream()
                .filter(c -> excludePublicId == null || !c.getPublicId().equals(excludePublicId))
                .filter(
                        c ->
                                excludePublicId == null
                                        || !hierarchy
                                                .descendantPublicIds(excludePublicId)
                                                .contains(c.getPublicId()))
                .map(
                        c ->
                                CatalogMappers.toDto(
                                        c,
                                        hierarchy.depthOf(c),
                                        categories.countByParentId(c.getId()),
                                        topics.countByCategoryId(c.getId())))
                .toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public CategoryDto create(CategoryWriteCommand command, String actorUsername) {
        validateName(command.name());
        ArtCategory category = new ArtCategory();
        applyParent(category, command.parentPublicId());
        category.setName(command.name().trim());
        category.setSlug(resolveSlug(command.slug(), command.name(), null));
        applyMutableFields(category, command);
        categories.save(category);
        auditApi.categoryCreated(actorUsername, category.getPublicId(), category.getName());
        return requireCategory(category.getPublicId());
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public CategoryDto update(UUID publicId, CategoryWriteCommand command, String actorUsername) {
        ArtCategory category =
                categories
                        .findByPublicId(publicId)
                        .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        validateName(command.name());
        applyParent(category, command.parentPublicId());
        category.setName(command.name().trim());
        if (StringUtils.hasText(command.slug())) {
            category.setSlug(resolveSlug(command.slug(), command.name(), category.getId()));
        }
        applyMutableFields(category, command);
        categories.save(category);
        auditApi.categoryUpdated(actorUsername, category.getPublicId(), category.getName());
        return requireCategory(category.getPublicId());
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void deactivate(UUID publicId, String actorUsername) {
        ArtCategory category =
                categories
                        .findByPublicId(publicId)
                        .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        if (!category.isActive()) {
            return;
        }
        category.setActive(false);
        auditApi.categoryDeactivated(actorUsername, category.getPublicId(), category.getName());
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @Transactional
    public void delete(UUID publicId, String actorUsername) {
        ArtCategory category =
                categories
                        .findByPublicId(publicId)
                        .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        long children = categories.countByParentId(category.getId());
        long topicCount = topics.countByCategoryId(category.getId());
        if (children > 0 || topicCount > 0) {
            throw new IllegalArgumentException(
                    "Category has "
                            + children
                            + " child categories and "
                            + topicCount
                            + " topics; deactivate instead of deleting");
        }
        String name = category.getName();
        categories.delete(category);
        auditApi.categoryDeleted(actorUsername, publicId, name);
    }

    private void applyParent(ArtCategory category, UUID parentPublicId) {
        ArtCategory parent = null;
        if (parentPublicId != null) {
            parent =
                    categories
                            .findByPublicId(parentPublicId)
                            .orElseThrow(() -> new IllegalArgumentException("Parent category not found"));
        }
        hierarchy.assertValidParent(category, parent);
        category.setParent(parent);
    }

    private void applyMutableFields(ArtCategory category, CategoryWriteCommand command) {
        category.setDescription(command.description());
        category.setContentType(command.contentType());
        category.setPromptGuidance(command.promptGuidance());
        category.setIcon(command.icon());
        category.setDisplayOrder(command.displayOrder());
        category.setActive(command.active());
    }

    private String resolveSlug(String requestedSlug, String name, Long existingId) {
        String base =
                StringUtils.hasText(requestedSlug)
                        ? SlugGenerator.fromName(requestedSlug)
                        : SlugGenerator.fromName(name);
        if (base.isBlank()) {
            throw new IllegalArgumentException("Slug cannot be empty");
        }
        return SlugGenerator.uniqueSlug(
                base,
                slug ->
                        existingId == null
                                ? categories.existsBySlug(slug)
                                : categories.existsBySlugAndIdNot(slug, existingId));
    }

    private static void validateName(String name) {
        if (!StringUtils.hasText(name)) {
            throw new IllegalArgumentException("Name is required");
        }
    }
}