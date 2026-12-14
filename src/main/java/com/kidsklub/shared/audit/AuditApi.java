package com.kidsklub.shared.audit;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AuditApi {

  void loginSuccess(String username, String maskedIp, UUID userPublicId);

  void loginFailure(String username, String maskedIp);

  void loginLockout(String username, String maskedIp);

  void loginUnlock(String actorUsername, UUID userPublicId, String targetUsername);

  void userCreated(String actorUsername, UUID userPublicId, String targetUsername);

  void userUpdated(String actorUsername, UUID userPublicId, String targetUsername);

  void userPasswordReset(String actorUsername, UUID userPublicId, String targetUsername);

  void categoryCreated(String actorUsername, UUID categoryPublicId, String name);

  void categoryUpdated(String actorUsername, UUID categoryPublicId, String name);

  void categoryDeactivated(String actorUsername, UUID categoryPublicId, String name);

  void categoryDeleted(String actorUsername, UUID categoryPublicId, String name);

  void topicCreated(String actorUsername, UUID topicPublicId, String title);

  void topicUpdated(String actorUsername, UUID topicPublicId, String title);

  void topicArchived(String actorUsername, UUID topicPublicId, String title);

  void topicStatusChanged(
      String actorUsername, UUID topicPublicId, String title, String fromStatus, String toStatus);

  void featureFlagChanged(String actorUsername, String configKey, String newValue);

  Page<AuditEvent> search(
      String actor, String action, String entityType, Instant from, Instant to, Pageable pageable);
}