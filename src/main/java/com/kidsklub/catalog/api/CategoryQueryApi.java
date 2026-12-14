package com.kidsklub.catalog.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryQueryApi {

    List<CategoryTreeNodeDto> categoryTree(boolean activeOnly);

    List<CategoryDto> flatCategories(boolean activeOnly);

    Optional<CategoryDto> findCategory(UUID publicId);

    long countCategories(boolean activeOnly);

    /** Category id and all descendant ids (inclusive). */
    List<Long> resolveCategorySubtreeIds(UUID categoryPublicId);
}