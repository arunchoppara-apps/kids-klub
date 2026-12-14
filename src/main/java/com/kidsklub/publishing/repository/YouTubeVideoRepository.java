package com.kidsklub.publishing.repository;

import com.kidsklub.publishing.domain.PublishState;
import com.kidsklub.publishing.domain.YouTubeVideo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface YouTubeVideoRepository extends JpaRepository<YouTubeVideo, Long> {

    List<YouTubeVideo> findByChannelIdAndPublishState(Long channelId, PublishState publishState);
}