package com.kidsklub.settings.api;

import org.springframework.stereotype.Component;

@Component
public class FeatureFlags {

  private final AppSettings settings;

  public FeatureFlags(AppSettings settings) {
    this.settings = settings;
  }

  public boolean scriptReviewGate() {
    return settings.getBoolean("feature.gate.script-review");
  }

  public boolean artworkReviewGate() {
    return settings.getBoolean("feature.gate.artwork-review");
  }

  public boolean youtubePublish() {
    return settings.getBoolean("feature.youtube-publish");
  }
}