package com.kidsklub.security.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfig {

  private static final String BCRYPT_ID = "bcrypt";

  @Bean
  PasswordEncoder passwordEncoder() {
    var bcrypt = new BCryptPasswordEncoder(12);
    var encoders = java.util.Map.<String, PasswordEncoder>of(BCRYPT_ID, bcrypt);
    var delegating = new DelegatingPasswordEncoder(BCRYPT_ID, encoders);
    delegating.setDefaultPasswordEncoderForMatches(bcrypt);
    return delegating;
  }
}