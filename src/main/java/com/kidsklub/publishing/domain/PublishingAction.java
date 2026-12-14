package com.kidsklub.publishing.domain;

public enum PublishingAction {
    UPLOAD_STARTED,
    UPLOAD_PROGRESS,
    UPLOAD_COMPLETED,
    THUMBNAIL_SET,
    METADATA_UPDATED,
    VERIFIED,
    UNSCHEDULED,
    FAILED
}