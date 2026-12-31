package com.example.portal.member.repository;

import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberRole;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByEmail(String email);

    boolean existsByRole(MemberRole role);

    Optional<MemberCredential> findCredentialByEmail(String email);

    // token 발급·갱신·폐기를 회원 단위로 직렬화한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForUpdate(Long id);
}
