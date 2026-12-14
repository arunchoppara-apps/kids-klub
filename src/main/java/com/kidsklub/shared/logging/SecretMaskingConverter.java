package com.kidsklub.shared.logging;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.regex.Pattern;

public class SecretMaskingConverter extends MessageConverter {

  private static final Pattern OPENAI_SK = Pattern.compile("sk-[A-Za-z0-9_-]{10,}");
  private static final Pattern GOOGLE_OAUTH = Pattern.compile("ya29\\.[\\w-]+");
  private static final Pattern REFRESH = Pattern.compile("1//[\\w-]+");
  private static final Pattern BEARER = Pattern.compile("Bearer \\S+");
  private static final Pattern PASSWORD_PARAM = Pattern.compile("password=\\S+");

  @Override
  public String convert(ILoggingEvent event) {
    String message = super.convert(event);
    if (message == null) {
      return null;
    }
    String masked = message;
    masked = OPENAI_SK.matcher(masked).replaceAll("sk-[REDACTED]");
    masked = GOOGLE_OAUTH.matcher(masked).replaceAll("ya29.[REDACTED]");
    masked = REFRESH.matcher(masked).replaceAll("1//[REDACTED]");
    masked = BEARER.matcher(masked).replaceAll("Bearer [REDACTED]");
    masked = PASSWORD_PARAM.matcher(masked).replaceAll("password=[REDACTED]");
    return masked;
  }
}