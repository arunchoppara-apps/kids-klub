package com.kidsklub.audio.repository;

import com.kidsklub.audio.domain.VoiceProfile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoiceProfileRepository extends JpaRepository<VoiceProfile, Long> {

    Optional<VoiceProfile> findByIsDefaultTrueAndActiveTrue();

    Optional<VoiceProfile> findByPublicId(UUID publicId);
}