package com.kidsklub.audit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kidsklub.shared.audit.AuditApi;
import com.kidsklub.shared.audit.AuditEvent;
import com.kidsklub.audit.domain.AuditLog;
import com.kidsklub.audit.repository.AuditLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class DefaultAuditService implements AuditApi {

  private final AuditLogRepository repository;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public DefaultAuditService(AuditLogRepository repository, ObjectMapper objectMapper, Clock clock) {
    this.repository = repository;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void loginSuccess(String username, String maskedIp, UUID userPublicId) {
    write(
        username,
        maskedIp,
        "LOGIN_SUCCESS",
        "AppUser",
        userPublicId,
        "SUCCESS",
        "User signed in",
        Map.of("ip", maskedIp));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void loginFailure(String username, String maskedIp) {
    write(
        safeActor(username),
        maskedIp,
        "LOGIN_FAILURE",
        "AppUser",
        null,
        "FAILURE",
        "Failed sign-in attempt",
        Map.of("ip", maskedIp));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void loginLockout(String username, String maskedIp) {
    write(
        safeActor(username),
        maskedIp,
        "LOGIN_LOCKOUT",
        "AppUser",
        null,
        "FAILURE",
        "Account locked after repeated failures",
        Map.of("ip", maskedIp));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void loginUnlock(String actorUsername, UUID userPublicId, String targetUsername) {
    write(
        actorUsername,
        null,
        "LOGIN_UNLOCK",
        "AppUser",
        userPublicId,
        "SUCCESS",
        "Unlocked user " + targetUsername,
        Map.of());
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void userCreated(String actorUsername, UUID userPublicId, String targetUsername) {
    write(
        actorUsername,
        null,
        "USER_CREATE",
        "AppUser",
        userPublicId,
        "SUCCESS",
        "Created user " + targetUsername,
        Map.of());
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void userUpdated(String actorUsername, UUID userPublicId, String targetUsername) {
    write(
        actorUsername,
        null,
        "USER_UPDATE",
        "AppUser",
        userPublicId,
        "SUCCESS",
        "Updated user " + targetUsername,
        Map.of());
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void userPasswordReset(String actorUsername, UUID userPublicId, String targetUsername) {
    write(
        actorUsername,
        null,
        "USER_PASSWORD_RESET",
        "AppUser",
        userPublicId,
        "SUCCESS",
        "Reset password for " + targetUsername,
        Map.of());
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void categoryCreated(String actorUsername, UUID categoryPublicId, String name) {
    write(
        actorUsername,
        null,
        "CATEGORY_CREATE",
        "ArtCategory",
        categoryPublicId,
        "SUCCESS",
        "Created category " + name,
        Map.of("name", name));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void categoryUpdated(String actorUsername, UUID categoryPublicId, String name) {
    write(
        actorUsername,
        null,
        "CATEGORY_UPDATE",
        "ArtCategory",
        categoryPublicId,
        "SUCCESS",
        "Updated category " + name,
        Map.of("name", name));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void categoryDeactivated(String actorUsername, UUID categoryPublicId, String name) {
    write(
        actorUsername,
        null,
        "CATEGORY_DEACTIVATE",
        "ArtCategory",
        categoryPublicId,
        "SUCCESS",
        "Deactivated category " + name,
        Map.of());
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void categoryDeleted(String actorUsername, UUID categoryPublicId, String name) {
    write(
        actorUsername,
        null,
        "CATEGORY_DELETE",
        "ArtCategory",
        categoryPublicId,
        "SUCCESS",
        "Deleted category " + name,
        Map.of());
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void topicCreated(String actorUsername, UUID topicPublicId, String title) {
    write(
        actorUsername,
        null,
        "TOPIC_CREATE",
        "ArtTopic",
        topicPublicId,
        "SUCCESS",
        "Created topic " + title,
        Map.of("title", title));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void topicUpdated(String actorUsername, UUID topicPublicId, String title) {
    write(
        actorUsername,
        null,
        "TOPIC_UPDATE",
        "ArtTopic",
        topicPublicId,
        "SUCCESS",
        "Updated topic " + title,
        Map.of("title", title));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void topicArchived(String actorUsername, UUID topicPublicId, String title) {
    write(
        actorUsername,
        null,
        "TOPIC_ARCHIVE",
        "ArtTopic",
        topicPublicId,
        "SUCCESS",
        "Archived topic " + title,
        Map.of());
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void topicStatusChanged(
      String actorUsername, UUID topicPublicId, String title, String fromStatus, String toStatus) {
    write(
        actorUsername,
        null,
        "TOPIC_STATUS",
        "ArtTopic",
        topicPublicId,
        "SUCCESS",
        "Topic " + title + ": " + fromStatus + " → " + toStatus,
        Map.of("from", fromStatus, "to", toStatus));
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void featureFlagChanged(String actorUsername, String configKey, String newValue) {
    write(
        actorUsername,
        null,
        "FEATURE_FLAG_UPDATE",
        "ApplicationConfiguration",
        null,
        "SUCCESS",
        "Feature flag " + configKey + " set to " + newValue,
        Map.of("key", configKey, "value", newValue));
  }

  @Override
  @Transactional(readOnly = true)
  public Page<AuditEvent> search(
      String actor, String action, String entityType, Instant from, Instant to, Pageable pageable) {
    Specification<AuditLog> spec = Specification.where(null);
    if (StringUtils.hasText(actor)) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("actor"), actor.trim()));
    }
    if (StringUtils.hasText(action)) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("action"), action.trim()));
    }
    if (StringUtils.hasText(entityType)) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("entityType"), entityType.trim()));
    }
    if (from != null) {
      spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
    }
    if (to != null) {
      spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("occurredAt"), to));
    }
    return repository.findAll(spec, pageable).map(this::toEvent);
  }

  private void write(
      String actor,
      String actorIp,
      String action,
      String entityType,
      UUID entityPublicId,
      String outcome,
      String summary,
      Map<String, String> details) {
    AuditLog row = new AuditLog();
    row.setOccurredAt(clock.instant());
    row.setActor(actor);
    row.setActorIp(actorIp);
    row.setAction(action);
    row.setEntityType(entityType);
    row.setEntityPublicId(entityPublicId);
    row.setOutcome(outcome);
    row.setSummary(summary);
    row.setDetailsJson(maskedDetailsJson(details));
    repository.save(row);
  }

  private String maskedDetailsJson(Map<String, String> details) {
    try {
      return objectMapper.writeValueAsString(details);
    } catch (JsonProcessingException ex) {
      return "{}";
    }
  }

  private static String safeActor(String username) {
    return username == null || username.isBlank() ? "unknown" : username;
  }

  private AuditEvent toEvent(AuditLog row) {
    return new AuditEvent(
        row.getOccurredAt(),
        row.getActor(),
        row.getActorIp(),
        row.getAction(),
        row.getEntityType(),
        row.getEntityPublicId(),
        row.getOutcome(),
        row.getSummary());
  }
}