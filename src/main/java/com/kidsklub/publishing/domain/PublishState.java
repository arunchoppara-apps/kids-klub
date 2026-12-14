package com.kidsklub.publishing.domain;

public enum PublishState {
    UPLOADING,
    UPLOADED,
    SCHEDULED_ON_YOUTUBE,
    LIVE,
    PRIVATE,
    MANUAL,
    REMOVED,
    FAILED
}