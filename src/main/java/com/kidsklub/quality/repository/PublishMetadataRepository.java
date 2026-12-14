package com.kidsklub.quality.repository;

import com.kidsklub.quality.domain.PublishMetadata;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublishMetadataRepository extends JpaRepository<PublishMetadata, Long> {

    Optional<PublishMetadata> findByProjectIdAndProjectVersion(Long projectId, int projectVersion);
}