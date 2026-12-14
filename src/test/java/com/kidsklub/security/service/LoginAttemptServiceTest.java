package com.kidsklub.security.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.kidsklub.security.config.SecurityProperties;
import com.kidsklub.security.domain.AppUser;
import com.kidsklub.security.repository.AppUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    @Mock
    private AppUserRepository users;

    private LoginAttemptService service;
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void setUp() {
        SecurityProperties props =
                new SecurityProperties(
                        new SecurityProperties.Lockout(
                                3,
                                Duration.ofMinutes(15),
                                2,
                                Duration.ofMinutes(15),
                                3,
                                Duration.ofMinutes(15),
                                Duration.ofMinutes(15)),
                        java.util.List.of());
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        service = new LoginAttemptService(props, users, clock);
    }

    @Test
    void progressiveDelayCapsAtEightSeconds() {
        service.recordFailure("alice", "1.1.1.1");
        service.recordFailure("alice", "1.1.1.1");
        service.recordFailure("alice", "1.1.1.1");
        assertThat(service.progressiveDelaySeconds("alice")).isEqualTo(4);
        service.recordFailure("alice", "1.1.1.1");
        assertThat(service.progressiveDelaySeconds("alice")).isEqualTo(8);
    }

    @Test
    void usernameFailuresLockAccount() {
        AppUser user = new AppUser();
        user.setUsername("alice");
        when(users.findByUsernameIgnoreCase("alice")).thenReturn(Optional.of(user));

        service.recordFailure("alice", "1.1.1.1");
        service.recordFailure("alice", "2.2.2.2");
        boolean locked = service.recordFailure("alice", "3.3.3.3");

        assertThat(locked).isTrue();
        assertThat(user.getLockedUntil()).isEqualTo(now.plus(Duration.ofMinutes(15)));
    }

    @Test
    void successClearsCounters() {
        service.recordFailure("bob", "9.9.9.9");
        assertThat(service.progressiveDelaySeconds("bob")).isPositive();
        service.clearOnSuccess("bob", "9.9.9.9");
        assertThat(service.progressiveDelaySeconds("bob")).isZero();
    }

    @Test
    void ipBucketBlocksAfterCap() {
        assertThat(service.isIpRateLimited("10.0.0.1")).isFalse();
        service.recordIpAttempt("10.0.0.1");
        service.recordIpAttempt("10.0.0.1");
        service.recordIpAttempt("10.0.0.1");
        assertThat(service.isIpRateLimited("10.0.0.1")).isTrue();
    }
}