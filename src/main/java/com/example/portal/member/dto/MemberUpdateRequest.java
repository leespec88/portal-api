package com.example.portal.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MemberUpdateRequest(@NotBlank @Size(max = 50) String name, @NotNull Long version) {

    // 검증과 저장이 같은 값을 보도록 검증 전에 공백을 제거한다.
    public MemberUpdateRequest {
        name = name == null ? null : name.strip();
    }
}
