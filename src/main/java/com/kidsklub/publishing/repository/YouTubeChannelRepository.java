package com.kidsklub.publishing.repository;

import com.kidsklub.publishing.domain.YouTubeChannel;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface YouTubeChannelRepository extends JpaRepository<YouTubeChannel, Long> {

    Optional<YouTubeChannel> findByYoutubeChannelId(String youtubeChannelId);

    Optional<YouTubeChannel> findByPublicId(UUID publicId);
}