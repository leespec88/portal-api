package com.example.portal.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 254) String email,
        // 가입 규칙과 같은 상한. BCrypt가 처리할 수 없는 입력을 막는다.
        @NotBlank @Size(max = 64) @Pattern(regexp = "[\\x20-\\x7E]*") String password) {

    @Override
    public String toString() {
        return "LoginRequest[email=****, password=****]";
    }
}
