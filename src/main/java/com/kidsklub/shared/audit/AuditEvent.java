package com.kidsklub.shared.audit;

import java.time.Instant;
import java.util.UUID;

public record AuditEvent(
    Instant occurredAt,
    String actor,
    String actorIp,
    String action,
    String entityType,
    UUID entityPublicId,
    String outcome,
    String summary) {}