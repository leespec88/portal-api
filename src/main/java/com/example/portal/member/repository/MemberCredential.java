package com.example.portal.member.repository;

// Entity를 영속성 컨텍스트에 올리지 않고 인증에 필요한 값만 읽는다.
public record MemberCredential(Long id, String passwordHash) {

    @Override
    public String toString() {
        return "MemberCredential[id=" + id + ", passwordHash=****]";
    }
}
