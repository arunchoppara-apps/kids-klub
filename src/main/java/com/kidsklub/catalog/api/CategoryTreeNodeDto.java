package com.kidsklub.catalog.api;

import java.util.List;
import java.util.UUID;

public record CategoryTreeNodeDto(
        UUID publicId,
        String name,
        String slug,
        boolean active,
        int depth,
        long topicCount,
        boolean hasChildren,
        List<CategoryTreeNodeDto> children) {}