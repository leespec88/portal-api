package com.example.portal.global.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class SecurityPropertiesTest {

    @Test
    void shortOrMissingSecretIsRejected() {
        for (String secret : new String[] {null, "${JWT_SECRET}", "x".repeat(31)}) {
            assertThatThrownBy(() ->
                    new JwtProperties(secret, "portal-api", Duration.ofMinutes(15), Duration.ofDays(14)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void wildcardOrUnresolvedOriginIsRejected() {
        for (String origin : new String[] {"*", "${CORS_ALLOWED_ORIGINS}", "https://a.example/path"}) {
            assertThatThrownBy(() -> new CorsProperties(List.of(origin)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
