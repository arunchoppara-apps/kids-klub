package com.kidsklub.security.service;

import com.kidsklub.security.config.BootstrapProperties;
import com.kidsklub.security.domain.AppUser;
import com.kidsklub.security.domain.AppUserRole;
import com.kidsklub.security.domain.Role;
import com.kidsklub.security.repository.AppUserRepository;
import java.time.Instant;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class AdminBootstrapper implements ApplicationRunner {

  private final AppUserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final BootstrapProperties bootstrap;
  private final Environment environment;

  public AdminBootstrapper(
      AppUserRepository users,
      PasswordEncoder passwordEncoder,
      BootstrapProperties bootstrap,
      Environment environment) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.bootstrap = bootstrap;
    this.environment = environment;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (users.count() > 0) {
      return;
    }
    String username = firstNonBlank(bootstrap.username(), environment.getProperty("KIDSKLUB_BOOTSTRAP_ADMIN_USERNAME"));
    String email = firstNonBlank(bootstrap.email(), environment.getProperty("KIDSKLUB_BOOTSTRAP_ADMIN_EMAIL"));
    String displayName =
        firstNonBlank(bootstrap.displayName(), environment.getProperty("KIDSKLUB_BOOTSTRAP_ADMIN_DISPLAY_NAME"));
    String password =
        firstNonBlank(bootstrap.password(), environment.getProperty("KIDSKLUB_BOOTSTRAP_ADMIN_PASSWORD"));

    if (!StringUtils.hasText(username)
        || !StringUtils.hasText(email)
        || !StringUtils.hasText(displayName)
        || !StringUtils.hasText(password)) {
      if (environment.acceptsProfiles(Profiles.of("prod"))) {
        throw new IllegalStateException(
            "No app users exist and bootstrap admin env vars are missing (KIDSKLUB_BOOTSTRAP_ADMIN_*)");
      }
      return;
    }

    AppUser admin = new AppUser();
    admin.setUsername(username.trim());
    admin.setEmail(email.trim());
    admin.setDisplayName(displayName.trim());
    admin.setPasswordHash(passwordEncoder.encode(password));
    admin.setEnabled(true);
    admin.setPasswordChangedAt(Instant.now());

    AppUserRole role = new AppUserRole();
    role.setUser(admin);
    role.setRole(Role.ADMIN);
    admin.getRoles().add(role);

    users.save(admin);
  }

  private static String firstNonBlank(String a, String b) {
    if (StringUtils.hasText(a)) {
      return a;
    }
    return b;
  }
}