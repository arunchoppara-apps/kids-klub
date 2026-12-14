package com.kidsklub.audio.repository;

import com.kidsklub.audio.domain.AudioTrack;
import com.kidsklub.audio.domain.AudioTrackKind;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AudioTrackRepository extends JpaRepository<AudioTrack, Long> {

    List<AudioTrack> findByKindAndActiveTrueOrderByTitleAsc(AudioTrackKind kind);
}