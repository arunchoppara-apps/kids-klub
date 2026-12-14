package com.kidsklub.shared.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "kidsklub.encryption")
public record CryptoProperties(String keys, String activeKey) {}