package com.example.portal.member.dto;

import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberRole;
import com.example.portal.member.domain.MemberStatus;
import java.time.Instant;

public record MemberResponse(
        Long id, String email, String name, MemberStatus status, MemberRole role,
        Instant createdAt, Instant updatedAt,
        long version) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getEmail(),
                member.getName(),
                member.getStatus(),
                member.getRole(),
                member.getCreatedAt(),
                member.getUpdatedAt(),
                member.getVersion());
    }
}
