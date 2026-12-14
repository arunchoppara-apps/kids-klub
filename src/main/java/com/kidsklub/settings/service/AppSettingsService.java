package com.kidsklub.settings.service;

import com.kidsklub.settings.domain.ApplicationConfiguration;
import com.kidsklub.settings.repository.ApplicationConfigurationRepository;
import com.kidsklub.settings.api.AppSettings;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppSettingsService implements AppSettings {

  private final ApplicationConfigurationRepository repository;
  private final Environment environment;
  private final ConfigSecretKeyValidator secretKeyValidator;
  private final Map<String, String> cache = new ConcurrentHashMap<>();
  private volatile Instant cacheExpiry = Instant.EPOCH;
  private static final Duration TTL = Duration.ofSeconds(30);

  public AppSettingsService(
      ApplicationConfigurationRepository repository,
      Environment environment,
      ConfigSecretKeyValidator secretKeyValidator) {
    this.repository = repository;
    this.environment = environment;
    this.secretKeyValidator = secretKeyValidator;
  }

  @Override
  public String getString(String key) {
    return resolve(key);
  }

  @Override
  public boolean getBoolean(String key) {
    return Boolean.parseBoolean(resolve(key));
  }

  @Override
  public double getDecimal(String key) {
    return Double.parseDouble(resolve(key));
  }

  @Override
  @Transactional
  public void saveOverride(String key, String value, String actor) {
    secretKeyValidator.rejectSecretLikeKey(key);
    ApplicationConfiguration row = repository
        .findByConfigKey(key)
        .orElseThrow(() -> new IllegalArgumentException("Unknown config key: " + key));
    if (!row.isEditable()) {
      throw new IllegalArgumentException("Key is not editable: " + key);
    }
    row.setConfigValue(value);
    row.setUpdatedBy(actor);
    cache.clear();
    cacheExpiry = Instant.EPOCH;
  }

  @Override
  public void evictCache() {
    cache.clear();
    cacheExpiry = Instant.EPOCH;
  }

  private String resolve(String key) {
    refreshCacheIfNeeded();
    if (cache.containsKey(key)) {
      return cache.get(key);
    }
    return environment.getProperty("kidsklub.settings." + key, "");
  }

  private void refreshCacheIfNeeded() {
    if (Instant.now().isBefore(cacheExpiry)) {
      return;
    }
    synchronized (this) {
      if (Instant.now().isBefore(cacheExpiry)) {
        return;
      }
      cache.clear();
      for (ApplicationConfiguration row : repository.findAll()) {
        cache.put(row.getConfigKey(), row.getConfigValue());
      }
      cacheExpiry = Instant.now().plus(TTL);
    }
  }
}