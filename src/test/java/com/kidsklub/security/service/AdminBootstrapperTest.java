package com.kidsklub.security.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.kidsklub.security.domain.Role;
import com.kidsklub.security.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminBootstrapperTest {

  @Autowired
  private AppUserRepository users;

  @Test
  void createsBootstrapAdminOnce() {
    assertThat(users.count()).isGreaterThanOrEqualTo(1);
    assertThat(users.findByUsernameIgnoreCase("bootstrap-admin"))
        .hasValueSatisfying(
            user ->
                assertThat(user.getRoles().stream().map(r -> r.getRole()))
                    .contains(Role.ADMIN));
  }
}