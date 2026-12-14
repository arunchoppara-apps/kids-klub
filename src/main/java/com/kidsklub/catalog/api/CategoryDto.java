package com.kidsklub.catalog.api;

import com.kidsklub.catalog.domain.ContentType;
import java.util.UUID;

public record CategoryDto(
        UUID publicId,
        UUID parentPublicId,
        String name,
        String slug,
        String description,
        ContentType contentType,
        String promptGuidance,
        String icon,
        int displayOrder,
        boolean active,
        int depth,
        long childCount,
        long topicCount) {}