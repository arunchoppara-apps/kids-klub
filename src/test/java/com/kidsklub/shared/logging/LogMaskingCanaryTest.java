package com.kidsklub.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class LogMaskingCanaryTest {

  @Test
  void masksCanaryOpenAiKeyInLogs() {
    var logger = LoggerFactory.getLogger(LogMaskingCanaryTest.class);
    PrintStream original = System.out;
    ByteArrayOutputStream capture = new ByteArrayOutputStream();
    System.setOut(new PrintStream(capture));
    try {
      logger.info("configured OPENAI_API_KEY=sk-canaryabcdefghijklmnop");
    } finally {
      System.setOut(original);
    }
    String output = capture.toString();
    assertThat(output).doesNotContain("sk-canaryabcdefghijklmnop");
  }
}