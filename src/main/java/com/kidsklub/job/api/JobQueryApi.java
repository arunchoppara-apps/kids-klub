package com.kidsklub.job.api;

import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface JobQueryApi {

    Page<JobSummaryView> listJobs(JobStatus status, JobType type, Pageable pageable);

    JobStatusView status(UUID jobPublicId);

    Optional<JobStatusView> findByPublicId(UUID jobPublicId);

    JobProgressView progress(UUID jobPublicId);

    long countActiveJobs();
}