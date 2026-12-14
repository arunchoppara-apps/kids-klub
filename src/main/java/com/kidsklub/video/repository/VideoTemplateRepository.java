package com.kidsklub.video.repository;

import com.kidsklub.video.domain.VideoFormat;
import com.kidsklub.video.domain.VideoTemplate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoTemplateRepository extends JpaRepository<VideoTemplate, Long> {

    Optional<VideoTemplate> findByFormatAndIsDefaultTrueAndActiveTrue(VideoFormat format);

    List<VideoTemplate> findByFormatAndActiveTrue(VideoFormat format);

    Optional<VideoTemplate> findByPublicId(UUID publicId);
}