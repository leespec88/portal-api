package com.example.portal.auth.dto;

public record TokenResponse(String accessToken, long expiresIn) {

    @Override
    public String toString() {
        return "TokenResponse[accessToken=****, expiresIn=" + expiresIn + "]";
    }
}
