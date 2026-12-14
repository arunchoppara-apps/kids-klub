package com.kidsklub.catalog.service;

import com.kidsklub.catalog.domain.TopicStatus;
import java.util.EnumSet;
import java.util.Set;

public final class TopicStatusPolicy {

    private static final Set<TopicStatus> ARCHIVABLE_FROM =
            EnumSet.complementOf(EnumSet.of(TopicStatus.IN_PRODUCTION, TopicStatus.ARCHIVED));

    private TopicStatusPolicy() {}

    public static void assertCanTransition(TopicStatus from, TopicStatus to) {
        if (from == to) {
            return;
        }
        if (to == TopicStatus.ARCHIVED) {
            if (!ARCHIVABLE_FROM.contains(from)) {
                throw new IllegalArgumentException("Cannot archive a topic that is in production");
            }
            return;
        }
        if (from == TopicStatus.ARCHIVED) {
            throw new IllegalArgumentException("Archived topics cannot change status");
        }
        boolean allowed =
                switch (from) {
                    case IDEA -> to == TopicStatus.READY;
                    case READY -> to == TopicStatus.IDEA || to == TopicStatus.IN_PRODUCTION;
                    case IN_PRODUCTION -> to == TopicStatus.PRODUCED;
                    case PRODUCED -> to == TopicStatus.PUBLISHED;
                    case PUBLISHED -> false;
                    case ARCHIVED -> false;
                };
        if (!allowed) {
            throw new IllegalArgumentException("Invalid status transition: " + from + " → " + to);
        }
    }

    public static boolean canTransitionTo(TopicStatus from, TopicStatus to) {
        try {
            assertCanTransition(from, to);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}