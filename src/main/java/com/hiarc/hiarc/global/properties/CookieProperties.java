package com.hiarc.hiarc.global.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cookie")
public record CookieProperties(String domain, String accessCookieName, String refreshCookieName) {}
