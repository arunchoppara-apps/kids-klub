package com.kidsklub.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;

class SecretMaskingConverterTest {

  @Test
  void masksSensitivePatterns() {
    var converter = new SecretMaskingConverter();
    var event = new LoggingEvent();
    event.setMessage(
        "key=sk-canaryabcdefghijklmnop token=Bearer abc.def ya29.short 1//refresh-x password=secret123");
    converter.start();
    String out = converter.convert(event);
    assertThat(out).doesNotContain("sk-canaryabcdefghijklmnop");
    assertThat(out).doesNotContain("Bearer abc.def");
    assertThat(out).doesNotContain("password=secret123");
    assertThat(out).contains("sk-[REDACTED]");
  }
}