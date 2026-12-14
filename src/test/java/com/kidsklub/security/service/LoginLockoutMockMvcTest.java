package com.kidsklub.security.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.kidsklub.security.repository.AppUserRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LoginLockoutMockMvcTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private AppUserRepository users;

  @Autowired
  private PasswordEncoder passwordEncoder;

  @Test
  @Transactional
  void lockoutAndGenericErrors() throws Exception {
    var user = users.findByUsernameIgnoreCase("bootstrap-admin").orElseThrow();
    user.setPasswordHash(passwordEncoder.encode("correct-password-12"));
    user.setLockedUntil(null);
    users.saveAndFlush(user);

    for (int i = 0; i < 10; i++) {
      String ip = i % 2 == 0 ? "198.51.100.1" : "198.51.100.2";
      mockMvc
          .perform(
              post("/login")
                  .param("username", user.getUsername())
                  .param("password", "wrong-password-1")
                  .with(csrf())
                  .with(
                      request -> {
                        request.setRemoteAddr(ip);
                        return request;
                      }))
          .andExpect(redirectedUrl("/login?error"));
    }

    var reloaded = users.findByUsernameIgnoreCase(user.getUsername()).orElseThrow();
    assertThat(reloaded.getLockedUntil()).isNotNull();
    assertThat(reloaded.getLockedUntil()).isAfter(Instant.now().minusSeconds(5));

    mockMvc
        .perform(
            post("/login")
                .param("username", user.getUsername())
                .param("password", "correct-password-12")
                .with(csrf()))
        .andExpect(redirectedUrl("/login?error"));
  }
}