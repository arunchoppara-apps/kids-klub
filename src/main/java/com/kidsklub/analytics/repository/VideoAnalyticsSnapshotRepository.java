package com.kidsklub.analytics.repository;

import com.kidsklub.analytics.domain.VideoAnalyticsSnapshot;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoAnalyticsSnapshotRepository extends JpaRepository<VideoAnalyticsSnapshot, Long> {

    List<VideoAnalyticsSnapshot> findBySnapshotDateBetweenOrderBySnapshotDateAsc(LocalDate from, LocalDate to);
}