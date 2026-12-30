package com.example.portal.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MemberCreateRequest(
        @NotBlank @Email @Size(max = 254) String email,
        // BCrypt는 72 byte까지만 처리하므로 ASCII로 제한한다.
        @NotBlank @Size(min = 10, max = 64) @Pattern(regexp = "[\\x20-\\x7E]*") String password,
        @NotBlank @Size(max = 50) String name) {

    // 검증과 저장이 같은 값을 보도록 검증 전에 공백을 제거한다.
    public MemberCreateRequest {
        name = name == null ? null : name.strip();
    }

    @Override
    public String toString() {
        return "MemberCreateRequest[email=****, password=****, name=****]";
    }
}
