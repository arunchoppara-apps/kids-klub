package com.kidsklub.shared.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class AesGcmEncryptor {

  private static final String VERSION = "v1";
  private static final int IV_BYTES = 12;
  private static final int TAG_BITS = 128;

  private final EncryptionKeyRing keyRing;
  private final SecureRandom random = new SecureRandom();

  public AesGcmEncryptor(EncryptionKeyRing keyRing) {
    this.keyRing = keyRing;
  }

  public String encrypt(String plaintext, byte[] aad) {
    try {
      String kid = keyRing.activeKeyId();
      byte[] iv = new byte[IV_BYTES];
      random.nextBytes(iv);
      byte[] ciphertext = cipher(Cipher.ENCRYPT_MODE, kid, iv, plaintext.getBytes(StandardCharsets.UTF_8), aad);
      ByteBuffer buf = ByteBuffer.allocate(iv.length + ciphertext.length);
      buf.put(iv);
      buf.put(ciphertext);
      String payload = Base64.getEncoder().encodeToString(buf.array());
      return VERSION + ":" + kid + ":" + payload;
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Encryption failed", ex);
    }
  }

  public String decrypt(String value, byte[] aad) {
    try {
      String[] parts = value.split(":", 3);
      if (parts.length != 3 || !VERSION.equals(parts[0])) {
        throw new IllegalArgumentException("Unsupported ciphertext format");
      }
      String kid = parts[1];
      byte[] combined = Base64.getDecoder().decode(parts[2]);
      ByteBuffer buf = ByteBuffer.wrap(combined);
      byte[] iv = new byte[IV_BYTES];
      buf.get(iv);
      byte[] ciphertext = new byte[buf.remaining()];
      buf.get(ciphertext);
      byte[] plain = cipher(Cipher.DECRYPT_MODE, kid, iv, ciphertext, aad);
      return new String(plain, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException ex) {
      throw new IllegalArgumentException("Decryption failed", ex);
    }
  }

  private byte[] cipher(int mode, String kid, byte[] iv, byte[] input, byte[] aad)
      throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    SecretKeySpec key = new SecretKeySpec(keyRing.keyBytes(kid), "AES");
    GCMParameterSpec spec = new GCMParameterSpec(TAG_BITS, iv);
    cipher.init(mode, key, spec);
    if (aad != null && aad.length > 0) {
      cipher.updateAAD(aad);
    }
    return cipher.doFinal(input);
  }
}