package com.kidsklub.security.service;

import com.kidsklub.security.config.SecurityProperties;
import com.kidsklub.security.repository.AppUserRepository;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginAttemptService {

  private final SecurityProperties.Lockout lockout;
  private final AppUserRepository users;
  private final Clock clock;
  private final Map<String, Bucket> ipBuckets = new ConcurrentHashMap<>();
  private final Map<String, Bucket> usernameIpBuckets = new ConcurrentHashMap<>();
  private final Map<String, Bucket> usernameBuckets = new ConcurrentHashMap<>();
  private final Map<String, AtomicInteger> consecutiveByUsername = new ConcurrentHashMap<>();

  public LoginAttemptService(SecurityProperties properties, AppUserRepository users, Clock clock) {
    this.lockout = properties.lockout();
    this.users = users;
    this.clock = clock;
  }

  public boolean isIpRateLimited(String clientIp) {
    return ipBucket(clientIp).getAvailableTokens() <= 0;
  }

  public void recordIpAttempt(String clientIp) {
    ipBucket(clientIp).tryConsume(1);
  }

  public int progressiveDelaySeconds(String username) {
    if (username == null || username.isBlank()) {
      return 0;
    }
    int n = consecutiveByUsername
        .computeIfAbsent(normalize(username), k -> new AtomicInteger(0))
        .get();
    if (n <= 0) {
      return 0;
    }
    int delay = 1 << Math.min(n - 1, 3);
    return Math.min(delay, 8);
  }

  public void applyProgressiveDelay(String username) {
    int seconds = progressiveDelaySeconds(username);
    if (seconds <= 0) {
      return;
    }
    try {
      Thread.sleep(seconds * 1000L);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
    }
  }

  @Transactional
  public boolean recordFailure(String username, String clientIp) {
    String userKey = normalize(username);
    String ipKey = clientIp == null ? "unknown" : clientIp;
    usernameIpBucket(userKey, ipKey).tryConsume(1);
    usernameBucket(userKey).tryConsume(1);
    consecutiveByUsername.computeIfAbsent(userKey, k -> new AtomicInteger(0)).incrementAndGet();

    boolean usernameIpExceeded =
        usernameIpBucket(userKey, ipKey).getAvailableTokens() == 0;
    boolean usernameExceeded = usernameBucket(userKey).getAvailableTokens() == 0;
    if (!usernameExceeded && !usernameIpExceeded) {
      return false;
    }
    return lockAccount(username);
  }

  @Transactional
  public boolean lockAccount(String username) {
    return users
        .findByUsernameIgnoreCase(username)
        .map(
            user -> {
              Instant until = clock.instant().plus(lockout.accountLockDuration());
              user.setLockedUntil(until);
              return true;
            })
        .orElse(false);
  }

  public void clearOnSuccess(String username, String clientIp) {
    String userKey = normalize(username);
    String ipKey = clientIp == null ? "unknown" : clientIp;
    usernameIpBuckets.remove(userKey + "|" + ipKey);
    usernameBuckets.remove(userKey);
    consecutiveByUsername.remove(userKey);
  }

  public void unlockAccount(String username) {
    users
        .findByUsernameIgnoreCase(username)
        .ifPresent(
            user -> {
              user.setLockedUntil(null);
              consecutiveByUsername.remove(normalize(username));
              usernameBuckets.remove(normalize(username));
            });
  }

  private Bucket ipBucket(String ip) {
    return ipBuckets.computeIfAbsent(ip, k -> newBucket(lockout.ipMaxAttempts(), lockout.ipWindow()));
  }

  private Bucket usernameIpBucket(String username, String ip) {
    String key = username + "|" + ip;
    return usernameIpBuckets.computeIfAbsent(
        key, k -> newBucket(lockout.usernameIpMaxFailures(), lockout.usernameIpWindow()));
  }

  private Bucket usernameBucket(String username) {
    return usernameBuckets.computeIfAbsent(
        username, k -> newBucket(lockout.usernameMaxFailures(), lockout.usernameWindow()));
  }

  private static Bucket newBucket(int capacity, Duration window) {
    Bandwidth limit = Bandwidth.classic(capacity, Refill.intervally(capacity, window));
    return Bucket.builder().addLimit(limit).build();
  }

  private static String normalize(String username) {
    return username == null ? "" : username.trim().toLowerCase();
  }
}