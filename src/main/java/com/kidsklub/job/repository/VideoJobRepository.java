package com.kidsklub.job.repository;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.job.domain.VideoJob;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VideoJobRepository extends JpaRepository<VideoJob, Long> {

    Optional<VideoJob> findByPublicId(UUID publicId);

    List<VideoJob> findByProjectIdOrderByCreatedAtDesc(Long projectId);

    long countByStatusIn(Collection<JobStatus> statuses);

    @Query("""
            select j from VideoJob j
            where (:status is null or j.status = :status)
              and (:type is null or j.jobType = :type)
            order by j.priority asc, j.createdAt desc
            """)
    Page<VideoJob> search(
            @Param("status") JobStatus status, @Param("type") JobType type, Pageable pageable);
}