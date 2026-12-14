package com.kidsklub.security.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kidsklub.security.domain.AppUser;
import com.kidsklub.security.domain.AppUserRole;
import com.kidsklub.security.domain.Role;
import com.kidsklub.security.service.KidsKlubUserDetails;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityMatrixTest {

  @Autowired
  private MockMvc mockMvc;

  static Stream<Arguments> routeExpectations() {
    return Stream.of(
        Arguments.of("/", null, 302),
        Arguments.of("/", Role.VIEWER, 200),
        Arguments.of("/", Role.ADMIN, 200),
        Arguments.of("/settings", Role.VIEWER, 403),
        Arguments.of("/settings", Role.ADMIN, 200),
        Arguments.of("/settings/users", Role.CONTENT_MANAGER, 403),
        Arguments.of("/settings/users", Role.ADMIN, 200),
        Arguments.of("/actuator/health", null, 200),
        Arguments.of("/actuator/info", Role.VIEWER, 403),
        Arguments.of("/actuator/info", Role.ADMIN, 200),
        Arguments.of("/login", null, 200),
        Arguments.of("/nimbus/css/nimbus.css", null, 200));
  }

  @ParameterizedTest
  @MethodSource("routeExpectations")
  void enforcesRoleMatrix(String path, Role role, int expectedStatus) throws Exception {
    var builder = get(path);
    if (role != null) {
      builder = builder.with(user(role));
    }
    mockMvc.perform(builder).andExpect(status().is(expectedStatus));
  }

  @Test
  void postWithoutCsrfIsForbidden() throws Exception {
    mockMvc.perform(post("/settings").with(user(Role.ADMIN))).andExpect(status().isForbidden());
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor user(Role role) {
    AppUser appUser = new AppUser();
    appUser.setUsername("u-" + role.name());
    appUser.setPasswordHash("{bcrypt}x");
    appUser.setEmail("u@example.com");
    appUser.setDisplayName("User");
    AppUserRole link = new AppUserRole();
    link.setUser(appUser);
    link.setRole(role);
    appUser.getRoles().add(link);
    return SecurityMockMvcRequestPostProcessors.user(new KidsKlubUserDetails(appUser));
  }
}