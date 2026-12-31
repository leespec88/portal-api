package com.example.portal.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.portal.auth.service.RefreshTokenService;
import com.example.portal.global.error.BusinessException;
import com.example.portal.global.error.ErrorCode;
import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberStatus;
import com.example.portal.member.dto.MemberCreateRequest;
import com.example.portal.member.dto.MemberUpdateRequest;
import com.example.portal.member.repository.MemberRepository;
import java.sql.SQLException;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberService = new MemberService(memberRepository, passwordEncoder, refreshTokenService);
    }

    private final MemberCreateRequest request =
            new MemberCreateRequest("Tester@Example.com", "password-1234", " 홍길동 ");

    @Test
    void createNormalizesInputAndHashesPassword() {
        given(passwordEncoder.encode("password-1234")).willReturn("hashed");
        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        given(memberRepository.saveAndFlush(captor.capture())).willAnswer(call -> call.getArgument(0));

        memberService.create(request);

        assertThat(captor.getValue().getEmail()).isEqualTo("tester@example.com");
        assertThat(captor.getValue().getName()).isEqualTo("홍길동");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(captor.getValue().getStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void createWithExistingEmailThrowsConflict() {
        given(memberRepository.existsByEmail("tester@example.com")).willReturn(true);

        assertErrorCode(() -> memberService.create(request), ErrorCode.CONFLICT);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void createRacingOnSameEmailThrowsConflict() {
        given(passwordEncoder.encode(any())).willReturn("hashed");
        ConstraintViolationException violation =
                new ConstraintViolationException("duplicate", new SQLException(), "uk_tb_members_email");
        given(memberRepository.saveAndFlush(any()))
                .willThrow(new DataIntegrityViolationException("duplicate", violation));

        assertErrorCode(() -> memberService.create(request), ErrorCode.CONFLICT);
    }

    @Test
    void unknownIdThrowsNotFound() {
        given(memberRepository.findById(1L)).willReturn(Optional.empty());

        assertErrorCode(() -> memberService.get(1L), ErrorCode.NOT_FOUND);
        assertErrorCode(() -> memberService.update(1L, new MemberUpdateRequest("name", 0L)), ErrorCode.NOT_FOUND);
        assertErrorCode(() -> memberService.deactivate(1L), ErrorCode.NOT_FOUND);
    }

    @Test
    void deactivateChangesStatus() {
        given(memberRepository.findById(1L))
                .willReturn(Optional.of(Member.create("tester@example.com", "hashed", "홍길동")));

        assertThat(memberService.deactivate(1L).status()).isEqualTo(MemberStatus.DEACTIVATED);
    }

    @Test
    void updateDeactivatedMemberIsRejected() {
        Member member = Member.create("tester@example.com", "hashed", "홍길동");
        member.deactivate();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertErrorCode(() -> memberService.update(1L, new MemberUpdateRequest("after", 0L)),
                ErrorCode.MEMBER_DEACTIVATED);
        assertThat(member.getName()).isEqualTo("홍길동");
    }

    @Test
    void reactivateChangesStatus() {
        Member member = Member.create("tester@example.com", "hashed", "홍길동");
        member.deactivate();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertThat(memberService.reactivate(1L).status()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void reactivateActiveMemberKeepsStatus() {
        given(memberRepository.findById(1L))
                .willReturn(Optional.of(Member.create("tester@example.com", "hashed", "홍길동")));

        assertThat(memberService.reactivate(1L).status()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void reactivateUnknownIdThrowsNotFound() {
        given(memberRepository.findById(1L)).willReturn(Optional.empty());

        assertErrorCode(() -> memberService.reactivate(1L), ErrorCode.NOT_FOUND);
    }

    @Test
    void updateWithStaleVersionIsRejected() {
        Member member = Member.create("tester@example.com", "hashed", "홍길동");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertErrorCode(() -> memberService.update(1L, new MemberUpdateRequest("after", 1L)),
                ErrorCode.CONCURRENT_UPDATE);
        assertThat(member.getName()).isEqualTo("홍길동");
    }

    private void assertErrorCode(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(errorCode));
    }
}
