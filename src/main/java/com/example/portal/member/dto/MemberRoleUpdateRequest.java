package com.example.portal.member.dto;

import com.example.portal.member.domain.MemberRole;
import jakarta.validation.constraints.NotNull;

public record MemberRoleUpdateRequest(@NotNull MemberRole role, @NotNull Long version) {
}
