package com.kidsklub.video.repository;

import com.kidsklub.video.domain.ProjectStatus;
import com.kidsklub.video.domain.VideoProject;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoProjectRepository extends JpaRepository<VideoProject, Long> {

    Optional<VideoProject> findByPublicId(UUID publicId);

    Page<VideoProject> findByStatusOrderByUpdatedAtAsc(ProjectStatus status, Pageable pageable);
}