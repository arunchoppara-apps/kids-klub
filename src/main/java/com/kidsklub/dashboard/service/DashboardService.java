package com.kidsklub.dashboard.service;

import com.kidsklub.catalog.api.CategoryQueryApi;
import com.kidsklub.catalog.api.DashboardTopicStatsDto;
import com.kidsklub.catalog.api.TopicQueryApi;
import com.kidsklub.job.api.JobQueryApi;
import com.kidsklub.shared.audit.AuditApi;
import com.kidsklub.shared.audit.AuditEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private final CategoryQueryApi categories;
    private final TopicQueryApi topics;
    private final AuditApi auditApi;
    private final JobQueryApi jobs;

    private volatile Instant expiresAt = Instant.EPOCH;
    private volatile DashboardSnapshot cached;

    public DashboardService(
            CategoryQueryApi categories, TopicQueryApi topics, AuditApi auditApi, JobQueryApi jobs) {
        this.categories = categories;
        this.topics = topics;
        this.auditApi = auditApi;
        this.jobs = jobs;
    }

    @Transactional(readOnly = true)
    public DashboardSnapshot snapshot() {
        if (Instant.now().isBefore(expiresAt) && cached != null) {
            return cached;
        }
        synchronized (this) {
            if (Instant.now().isBefore(expiresAt) && cached != null) {
                return cached;
            }
            DashboardTopicStatsDto topicStats = topics.topicStats();
            long categoryCount = categories.countCategories(true);
            List<AuditEvent> recent =
                    auditApi
                            .search(null, null, null, null, null, PageRequest.of(0, 20))
                            .getContent();
            long activeJobs = jobs.countActiveJobs();
            cached = new DashboardSnapshot(topicStats, categoryCount, activeJobs, recent);
            expiresAt = Instant.now().plus(CACHE_TTL);
            return cached;
        }
    }

    public record DashboardSnapshot(
            DashboardTopicStatsDto topicStats,
            long activeCategoryCount,
            long activeJobs,
            List<AuditEvent> recentActivity) {}
}