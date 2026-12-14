package com.kidsklub.quality.repository;

import com.kidsklub.quality.domain.VideoQualityReport;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoQualityReportRepository extends JpaRepository<VideoQualityReport, Long> {

    List<VideoQualityReport> findByProjectIdAndProjectVersionOrderByCheckedAtDesc(Long projectId, int projectVersion);
}