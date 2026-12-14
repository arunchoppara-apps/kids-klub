package com.kidsklub.shared.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class AesGcmEncryptorTest {

  private AesGcmEncryptor encryptor;

  @BeforeEach
  void setUp() {
    CryptoProperties props =
        new CryptoProperties("k1:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "k1");
    MockEnvironment env = new MockEnvironment();
    EncryptionKeyRing ring = new EncryptionKeyRing(props, env);
    encryptor = new AesGcmEncryptor(ring);
  }

  @Test
  void roundTripWithAad() {
    byte[] aad = "oauth_credential:uuid:access_token".getBytes();
    String cipher = encryptor.encrypt("hello-secret", aad);
    assertThat(cipher).startsWith("v1:k1:");
    assertThat(encryptor.decrypt(cipher, aad)).isEqualTo("hello-secret");
  }

  @Test
  void tamperFailsTagValidation() {
    byte[] aad = "table:id:col".getBytes();
    String cipher = encryptor.encrypt("payload", aad);
    String tampered = cipher.substring(0, cipher.length() - 2) + "AA";
    assertThatThrownBy(() -> encryptor.decrypt(tampered, aad)).isInstanceOf(IllegalArgumentException.class);
  }
}