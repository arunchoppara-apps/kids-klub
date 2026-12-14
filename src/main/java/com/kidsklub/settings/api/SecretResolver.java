package com.kidsklub.settings.api;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class SecretResolver {

  private final Environment environment;

  public SecretResolver(Environment environment) {
    this.environment = environment;
  }

  public boolean isConfigured(String envKey) {
    if (!StringUtils.hasText(envKey)) {
      return false;
    }
    return StringUtils.hasText(environment.getProperty(envKey));
  }

  public String resolve(String envKey) {
    if (!isConfigured(envKey)) {
      throw new IllegalStateException("Secret not configured: " + envKey);
    }
    return environment.getProperty(envKey);
  }
}