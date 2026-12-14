package com.kidsklub.catalog.api;

import com.kidsklub.catalog.domain.TopicStatus;
import java.util.Map;

public record DashboardTopicStatsDto(long totalTopics, Map<TopicStatus, Long> countByStatus) {}