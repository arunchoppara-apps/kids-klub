package com.kidsklub.settings.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ConfigSecretKeyValidatorTest {

  @Test
  void rejectsSecretLikeKeys() {
    var validator = new ConfigSecretKeyValidator();
    assertThatThrownBy(() -> validator.rejectSecretLikeKey("openai.api_key"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}