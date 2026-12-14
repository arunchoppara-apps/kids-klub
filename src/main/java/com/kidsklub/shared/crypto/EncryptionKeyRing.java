package com.kidsklub.shared.crypto;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class EncryptionKeyRing {

  private final String activeKeyId;
  private final Map<String, byte[]> keys;

  public EncryptionKeyRing(CryptoProperties properties, Environment environment) {
    String raw =
        firstNonBlank(properties.keys(), environment.getProperty("KIDSKLUB_ENCRYPTION_KEYS"));
    if (!StringUtils.hasText(raw)) {
      throw new IllegalStateException("KIDSKLUB_ENCRYPTION_KEYS (or kidsklub.encryption.keys) is required");
    }
    this.keys = parseKeys(raw);
    String active =
        firstNonBlank(properties.activeKey(), environment.getProperty("KIDSKLUB_ENCRYPTION_ACTIVE_KEY"));
    this.activeKeyId = StringUtils.hasText(active) ? active : keys.keySet().iterator().next();
    if (!keys.containsKey(activeKeyId)) {
      throw new IllegalStateException("Active encryption key id not found: " + activeKeyId);
    }
  }

  public String activeKeyId() {
    return activeKeyId;
  }

  public byte[] keyBytes(String keyId) {
    byte[] material = keys.get(keyId);
    if (material == null) {
      throw new IllegalArgumentException("Unknown key id: " + keyId);
    }
    return material;
  }

  private static Map<String, byte[]> parseKeys(String raw) {
    Map<String, byte[]> parsed = new LinkedHashMap<>();
    for (String token : raw.split(",")) {
      String part = token.trim();
      if (part.isEmpty()) {
        continue;
      }
      int colon = part.indexOf(':');
      if (colon <= 0) {
        throw new IllegalArgumentException("Invalid key entry (expected kid:base64): " + part);
      }
      String kid = part.substring(0, colon);
      byte[] bytes = Base64.getDecoder().decode(part.substring(colon + 1));
      if (bytes.length != 32) {
        throw new IllegalArgumentException("Key " + kid + " must decode to 32 bytes");
      }
      parsed.put(kid, bytes);
    }
    if (parsed.isEmpty()) {
      throw new IllegalArgumentException("No encryption keys configured");
    }
    return Map.copyOf(parsed);
  }

  private static String firstNonBlank(String a, String b) {
    return StringUtils.hasText(a) ? a : b;
  }
}