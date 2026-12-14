package com.kidsklub.catalog.api;

import java.util.UUID;

public interface TopicLifecycleApi {

    void markInProduction(UUID topicPublicId, String actorUsername);

    void markProduced(UUID topicPublicId, String actorUsername);

    void markPublished(UUID topicPublicId, String actorUsername);

    void incrementProductionCount(UUID topicPublicId, String actorUsername);
}