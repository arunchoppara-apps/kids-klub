package com.kidsklub.catalog.api;

import com.kidsklub.catalog.service.TopicService;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TopicLifecycleService implements TopicLifecycleApi {

    private final TopicService topicService;

    public TopicLifecycleService(TopicService topicService) {
        this.topicService = topicService;
    }

    @Override
    public void markInProduction(UUID topicPublicId, String actorUsername) {
        topicService.markInProduction(topicPublicId, actorUsername);
    }

    @Override
    public void markProduced(UUID topicPublicId, String actorUsername) {
        topicService.markProduced(topicPublicId, actorUsername);
    }

    @Override
    public void markPublished(UUID topicPublicId, String actorUsername) {
        topicService.markPublished(topicPublicId, actorUsername);
    }

    @Override
    public void incrementProductionCount(UUID topicPublicId, String actorUsername) {
        topicService.incrementProductionCount(topicPublicId, actorUsername);
    }
}