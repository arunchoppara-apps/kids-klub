package com.kidsklub.catalog.service;

import com.kidsklub.catalog.domain.ContentType;
import java.util.UUID;

public record CategoryWriteCommand(
        String name,
        UUID parentPublicId,
        String slug,
        String description,
        ContentType contentType,
        String promptGuidance,
        String icon,
        int displayOrder,
        boolean active) {}