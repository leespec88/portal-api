package com.example.portal.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

import com.example.portal.TestcontainersConfiguration;
import com.example.portal.global.error.BusinessException;
import com.example.portal.global.error.ErrorCode;
import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberStatus;
import com.example.portal.member.dto.MemberCreateRequest;
import com.example.portal.member.dto.MemberPageResponse;
import com.example.portal.member.dto.MemberResponse;
import com.example.portal.member.dto.MemberUpdateRequest;
import com.example.portal.member.repository.MemberRepository;
import com.example.portal.member.service.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MemberDataIntegrityTest {

    @Autowired
    private MemberService memberService;

    @MockitoSpyBean
    private MemberRepository memberRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void staleUpdateDoesNotReactivateDeactivatedMember() {
        Long id = save("stale@example.com").getId();
        TransactionTemplate outer = new TransactionTemplate(transactionManager);
        TransactionTemplate concurrent = new TransactionTemplate(transactionManager);
        concurrent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> outer.executeWithoutResult(status -> {
            memberRepository.findById(id).orElseThrow();
            concurrent.executeWithoutResult(inner -> memberService.deactivate(id));
            memberService.update(id, new MemberUpdateRequest("renamed", 0L));
        })).isInstanceOf(OptimisticLockingFailureException.class);

        Member result = memberRepository.findById(id).orElseThrow();
        assertThat(result.getStatus()).isEqualTo(MemberStatus.DEACTIVATED);
        assertThat(result.getName()).isEqualTo("tester");
    }

    // 존재 확인을 통과한 동시 가입을 재현한다.
    @Test
    void duplicateEmailPastExistenceCheckIsConflict() {
        save("race@example.com");
        doReturn(false).when(memberRepository).existsByEmail("race@example.com");

        assertThatThrownBy(() -> memberService.create(
                new MemberCreateRequest("race@example.com", "password-1234", "second")))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(ErrorCode.CONFLICT));
    }

    @Test
    void uppercaseEmailViolatesCheckConstraint() {
        assertThatThrownBy(() -> save("Upper@example.com"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining("ck_tb_members_email_lower");
    }

    @Test
    void pageIsSortedByIdDescendingWithMetadata() {
        Long older = save("older@example.com").getId();
        Long newer = save("newer@example.com").getId();
        long total = memberRepository.count();

        MemberPageResponse page = memberService.getPage(0, 2);

        assertThat(page.content()).extracting(MemberResponse::id).containsExactly(newer, older);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(total);
        assertThat(page.totalPages()).isEqualTo((int) Math.ceil(total / 2.0));
    }

    private Member save(String email) {
        return memberRepository.saveAndFlush(Member.create(email, "hashed", "tester"));
    }
}
