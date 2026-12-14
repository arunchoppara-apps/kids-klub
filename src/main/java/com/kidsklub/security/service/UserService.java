package com.kidsklub.security.service;

import com.kidsklub.shared.audit.AuditApi;
import com.kidsklub.security.domain.AppUser;
import com.kidsklub.security.domain.AppUserRole;
import com.kidsklub.security.domain.Role;
import com.kidsklub.security.repository.AppUserRepository;
import com.kidsklub.security.web.UserForm;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

  public static final int MIN_PASSWORD_LENGTH = 12;

  private final AppUserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final LoginAttemptService loginAttempts;
  private final AuditApi auditApi;
  private final Clock clock;

  public UserService(
      AppUserRepository users,
      PasswordEncoder passwordEncoder,
      LoginAttemptService loginAttempts,
      AuditApi auditApi,
      Clock clock) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.loginAttempts = loginAttempts;
    this.auditApi = auditApi;
    this.clock = clock;
  }

  @PreAuthorize("hasRole('ADMIN')")
  @Transactional(readOnly = true)
  public List<AppUser> listUsers() {
    return users.findAll();
  }

  @PreAuthorize("hasRole('ADMIN')")
  @Transactional(readOnly = true)
  public AppUser requireUser(UUID publicId) {
    return users
        .findByPublicId(publicId)
        .orElseThrow(() -> new IllegalArgumentException("User not found"));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @Transactional
  public AppUser create(UserForm form, String actorUsername) {
    validatePassword(form.getPassword());
    if (users.findByUsernameIgnoreCase(form.getUsername()).isPresent()) {
      throw new IllegalArgumentException("Username already exists");
    }
    AppUser user = new AppUser();
    applyForm(user, form, true);
    users.save(user);
    auditApi.userCreated(actorUsername, user.getPublicId(), user.getUsername());
    return user;
  }

  @PreAuthorize("hasRole('ADMIN')")
  @Transactional
  public AppUser update(UUID publicId, UserForm form, String actorUsername, UUID actorPublicId) {
    AppUser user = requireUser(publicId);
    if (!user.isEnabled() && form.isEnabled()) {
      // ok
    } else if (user.isEnabled() && !form.isEnabled()) {
      ensureNotSelfDisable(publicId, actorPublicId);
      ensureAdminRemains(user, form);
    }
    applyForm(user, form, false);
    if (!form.isEnabled()) {
      ensureAtLeastOneActiveAdmin(user);
    }
    auditApi.userUpdated(actorUsername, user.getPublicId(), user.getUsername());
    return user;
  }

  @PreAuthorize("hasRole('ADMIN')")
  @Transactional
  public void resetPassword(UUID publicId, String newPassword, String actorUsername) {
    validatePassword(newPassword);
    AppUser user = requireUser(publicId);
    user.setPasswordHash(passwordEncoder.encode(newPassword));
    user.setPasswordChangedAt(clock.instant());
    auditApi.userPasswordReset(actorUsername, user.getPublicId(), user.getUsername());
  }

  @PreAuthorize("hasRole('ADMIN')")
  @Transactional
  public void unlock(UUID publicId, String actorUsername) {
    AppUser user = requireUser(publicId);
    loginAttempts.unlockAccount(user.getUsername());
    user.setLockedUntil(null);
    auditApi.loginUnlock(actorUsername, user.getPublicId(), user.getUsername());
  }

  @PreAuthorize("isAuthenticated()")
  @Transactional
  public void changeOwnPassword(UUID publicId, String currentPassword, String newPassword) {
    validatePassword(newPassword);
    AppUser user = requireUser(publicId);
    if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
      throw new IllegalArgumentException("Current password is incorrect");
    }
    user.setPasswordHash(passwordEncoder.encode(newPassword));
    user.setPasswordChangedAt(clock.instant());
  }

  @Transactional
  public void recordLogin(UUID publicId) {
    users.findByPublicId(publicId).ifPresent(u -> u.setLastLoginAt(clock.instant()));
  }

  private void applyForm(AppUser user, UserForm form, boolean creating) {
    user.setUsername(form.getUsername().trim());
    user.setEmail(form.getEmail().trim());
    user.setDisplayName(form.getDisplayName().trim());
    user.setEnabled(form.isEnabled());
    if (creating) {
      validatePassword(form.getPassword());
      user.setPasswordHash(passwordEncoder.encode(form.getPassword()));
      user.setPasswordChangedAt(clock.instant());
    }
    Set<Role> desired = form.getRoles() == null ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(form.getRoles());
    if (desired.isEmpty()) {
      throw new IllegalArgumentException("At least one role is required");
    }
    user.getRoles().clear();
    for (Role role : desired) {
      AppUserRole link = new AppUserRole();
      link.setUser(user);
      link.setRole(role);
      user.getRoles().add(link);
    }
  }

  private void ensureNotSelfDisable(UUID targetId, UUID actorId) {
    if (targetId.equals(actorId)) {
      throw new IllegalArgumentException("You cannot disable your own account");
    }
  }

  private void ensureAdminRemains(AppUser user, UserForm form) {
    boolean wasAdmin = user.getRoles().stream().anyMatch(r -> r.getRole() == Role.ADMIN);
    boolean willBeAdmin = form.getRoles() != null && form.getRoles().contains(Role.ADMIN);
    if (wasAdmin && (!form.isEnabled() || !willBeAdmin)) {
      ensureAtLeastOneActiveAdmin(user);
    }
  }

  private void ensureAtLeastOneActiveAdmin(AppUser excluding) {
    long activeAdmins =
        users.findAll().stream()
            .filter(u -> u.isEnabled() && !u.getPublicId().equals(excluding.getPublicId()))
            .filter(u -> u.getRoles().stream().anyMatch(r -> r.getRole() == Role.ADMIN))
            .count();
    boolean selfStillAdmin =
        excluding.isEnabled()
            && excluding.getRoles().stream().anyMatch(r -> r.getRole() == Role.ADMIN);
    if (activeAdmins == 0 && !selfStillAdmin) {
      throw new IllegalArgumentException("At least one active ADMIN must remain");
    }
  }

  public static void validatePassword(String password) {
    if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
      throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
    }
  }
}