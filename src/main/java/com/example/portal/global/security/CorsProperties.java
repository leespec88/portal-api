package com.example.portal.global.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("portal.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        // 미설정(치환되지 않은 placeholder)이나 wildcard를 허용하지 않는다.
        if (allowedOrigins == null || allowedOrigins.isEmpty()
                || !allowedOrigins.stream().allMatch(origin -> origin.matches("https?://[^*/]+"))) {
            throw new IllegalArgumentException("CORS_ALLOWED_ORIGINS는 http(s)://host[:port] 형식이어야 합니다.");
        }
    }
}
