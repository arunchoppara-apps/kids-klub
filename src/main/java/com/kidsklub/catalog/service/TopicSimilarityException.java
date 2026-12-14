package com.kidsklub.catalog.service;

import java.util.UUID;

public class TopicSimilarityException extends RuntimeException {

    private final UUID similarTopicPublicId;
    private final String similarTitle;
    private final double score;

    public TopicSimilarityException(UUID similarTopicPublicId, String similarTitle, double score) {
        super(
                "Similar topic already exists: \""
                        + similarTitle
                        + "\" (similarity "
                        + String.format("%.0f%%", score * 100)
                        + ")");
        this.similarTopicPublicId = similarTopicPublicId;
        this.similarTitle = similarTitle;
        this.score = score;
    }

    public UUID similarTopicPublicId() {
        return similarTopicPublicId;
    }

    public String similarTitle() {
        return similarTitle;
    }

    public double score() {
        return score;
    }
}