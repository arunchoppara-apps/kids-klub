package com.kidsklub.job.repository;

import com.kidsklub.job.domain.ResourceClass;
import com.kidsklub.job.domain.StepStatus;
import com.kidsklub.job.domain.VideoJobStep;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VideoJobStepRepository extends JpaRepository<VideoJobStep, Long> {

    List<VideoJobStep> findByJobIdOrderByStepOrderAsc(Long jobId);

    long countByStatusAndResourceClass(StepStatus status, ResourceClass resourceClass);

  long countByStatus(StepStatus status);

    @Query("""
            select s from VideoJobStep s
            where s.status = com.kidsklub.job.domain.StepStatus.READY
              and s.resourceClass = :resourceClass
              and (s.notBefore is null or s.notBefore <= :now)
            order by s.priority asc, s.id asc
            """)
    List<VideoJobStep> findClaimCandidates(
            @Param("resourceClass") ResourceClass resourceClass, @Param("now") Instant now, Pageable pageable);

    @Query("""
            select s from VideoJobStep s
            where s.status = com.kidsklub.job.domain.StepStatus.RUNNING
              and s.leaseExpiresAt < :now
            """)
    List<VideoJobStep> findRunningWithExpiredLease(@Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update VideoJobStep s set s.status = :running,
                s.leaseOwner = :leaseOwner,
                s.leaseExpiresAt = :leaseExpiresAt,
                s.startedAt = :startedAt,
                s.attempt = s.attempt + 1
            where s.id = :id and s.status = :ready and s.version = :version
            """)
    int claimStep(
            @Param("id") Long id,
            @Param("version") Long version,
            @Param("ready") StepStatus ready,
            @Param("running") StepStatus running,
            @Param("leaseOwner") String leaseOwner,
            @Param("leaseExpiresAt") Instant leaseExpiresAt,
            @Param("startedAt") Instant startedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value =
                    """
            update video_job_step
            set lease_expires_at = :leaseExpiresAt,
                heartbeat_at = :heartbeatAt,
                version = version + 1
            where id = :id and status = 'RUNNING' and lease_owner = :leaseOwner and attempt = :attempt
            """,
            nativeQuery = true)
    int heartbeatFence(
            @Param("id") long id,
            @Param("leaseOwner") String leaseOwner,
            @Param("attempt") int attempt,
            @Param("leaseExpiresAt") Instant leaseExpiresAt,
            @Param("heartbeatAt") Instant heartbeatAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value =
                    """
            update video_job_step
            set progress_percent = :progress,
                version = version + 1
            where id = :id and status = 'RUNNING' and lease_owner = :leaseOwner and attempt = :attempt
            """,
            nativeQuery = true)
    int progressFence(
            @Param("id") long id,
            @Param("leaseOwner") String leaseOwner,
            @Param("attempt") int attempt,
            @Param("progress") int progress);
}