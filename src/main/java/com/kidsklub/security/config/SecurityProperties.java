package com.kidsklub.security.config;

import java.time.Duration;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "kidsklub.security")
@Validated
public record SecurityProperties(Lockout lockout, java.util.List<String> loginAllowedCidrs) {

    public SecurityProperties {
        if (lockout == null) {
            lockout =
                    new Lockout(
                            30,
                            Duration.ofMinutes(15),
                            5,
                            Duration.ofMinutes(15),
                            10,
                            Duration.ofMinutes(15),
                            Duration.ofMinutes(15));
        }
        loginAllowedCidrs =
                loginAllowedCidrs == null ? java.util.List.of() : java.util.List.copyOf(loginAllowedCidrs);
    }

    public record Lockout(
            @Positive int ipMaxAttempts,
            Duration ipWindow,
            @Positive int usernameIpMaxFailures,
            Duration usernameIpWindow,
            @Positive int usernameMaxFailures,
            Duration usernameWindow,
            Duration accountLockDuration) {

        public Lockout {
            if (ipWindow == null) {
                ipWindow = Duration.ofMinutes(15);
            }
            if (usernameIpWindow == null) {
                usernameIpWindow = Duration.ofMinutes(15);
            }
            if (usernameWindow == null) {
                usernameWindow = Duration.ofMinutes(15);
            }
            if (accountLockDuration == null) {
                accountLockDuration = Duration.ofMinutes(15);
            }
        }
    }
}