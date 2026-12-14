package com.kidsklub.audio.repository;

import com.kidsklub.audio.domain.AudioAsset;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AudioAssetRepository extends JpaRepository<AudioAsset, Long> {}