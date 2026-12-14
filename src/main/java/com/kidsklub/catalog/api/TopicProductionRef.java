package com.kidsklub.catalog.api;

import java.util.UUID;

public record TopicProductionRef(long topicId, long categoryId, String title, UUID publicId) {}