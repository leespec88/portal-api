package com.example.portal.auth.service;

import java.time.Duration;
import java.time.Instant;

public record IssuedTokens(
        String accessToken, Duration accessTokenTtl, String refreshToken, Instant refreshTokenExpiresAt) {

    @Override
    public String toString() {
        return "IssuedTokens[accessToken=****, refreshToken=****]";
    }
}
