package com.example.portal.member.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.portal.TestcontainersConfiguration;
import com.example.portal.global.config.JpaAuditingConfig;
import com.example.portal.member.domain.Member;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class MemberRepositoryTest {

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void savePopulatesAuditColumns() {
        Member member = memberRepository.saveAndFlush(Member.create("tester@example.com", "hashed", "tester"));

        assertThat(member.getId()).isNotNull();
        assertThat(member.getCreatedAt()).isNotNull();
        assertThat(member.getUpdatedAt()).isNotNull();
        assertThat(memberRepository.existsByEmail("tester@example.com")).isTrue();
    }

    @Test
    void duplicateEmailViolatesUniqueConstraint() {
        memberRepository.saveAndFlush(Member.create("tester@example.com", "hashed", "first"));

        assertThatThrownBy(() ->
                memberRepository.saveAndFlush(Member.create("tester@example.com", "hashed", "second")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
