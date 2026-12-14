package com.kidsklub.settings.service;

import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ConfigSecretKeyValidator {

  private static final Pattern SECRET_LIKE =
      Pattern.compile("(?i).*(api[_-]?key|secret|password|token|credential).*");

  public void rejectSecretLikeKey(String key) {
    if (key != null && SECRET_LIKE.matcher(key).matches()) {
      throw new IllegalArgumentException("Secret-like configuration keys cannot be stored in the database");
    }
  }
}