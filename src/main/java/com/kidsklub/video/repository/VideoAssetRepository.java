package com.kidsklub.video.repository;

import com.kidsklub.video.domain.VideoAsset;
import com.kidsklub.video.domain.VideoAssetKind;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoAssetRepository extends JpaRepository<VideoAsset, Long> {

    List<VideoAsset> findByProjectIdAndKind(Long projectId, VideoAssetKind kind);
}