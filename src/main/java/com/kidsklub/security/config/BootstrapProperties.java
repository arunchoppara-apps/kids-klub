package com.kidsklub.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "kidsklub.bootstrap.admin")
public record BootstrapProperties(String username, String email, String displayName, String password) {}