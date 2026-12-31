package com.example.portal.member.service;

import com.example.portal.auth.service.RefreshTokenService;
import com.example.portal.global.error.BusinessException;
import com.example.portal.global.error.ErrorCode;
import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberRole;
import com.example.portal.member.domain.MemberStatus;
import com.example.portal.member.dto.MemberCreateRequest;
import com.example.portal.member.dto.MemberPageResponse;
import com.example.portal.member.dto.MemberResponse;
import com.example.portal.member.dto.MemberRoleUpdateRequest;
import com.example.portal.member.dto.MemberUpdateRequest;
import com.example.portal.member.repository.MemberRepository;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private static final String EMAIL_UNIQUE_CONSTRAINT = "uk_tb_members_email";

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public MemberResponse create(MemberCreateRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.CONFLICT);
        }
        Member member = Member.create(email, passwordEncoder.encode(request.password()), request.name());
        return MemberResponse.from(save(member));
    }

    // 최초 관리자 생성용. ADMIN이 이미 있으면 아무것도 하지 않는다.
    @Transactional
    public boolean createAdminIfAbsent(MemberCreateRequest request) {
        if (memberRepository.existsByRole(MemberRole.ADMIN)) {
            return false;
        }
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        // 기존 계정을 관리자로 승격하지 않는다.
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.CONFLICT);
        }
        Member member = Member.create(email, passwordEncoder.encode(request.password()), request.name());
        member.changeRole(MemberRole.ADMIN);
        save(member);
        return true;
    }

    @Transactional(readOnly = true)
    public MemberResponse get(Long id) {
        return MemberResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public MemberPageResponse getPage(int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        return MemberPageResponse.from(memberRepository.findAll(pageRequest).map(MemberResponse::from));
    }

    @Transactional
    public MemberResponse update(Long id, MemberUpdateRequest request) {
        Member member = findModifiable(id, request.version());
        member.changeName(request.name());
        // 응답의 updatedAt이 갱신된 값이 되도록 먼저 flush한다.
        memberRepository.flush();
        return MemberResponse.from(member);
    }

    @Transactional
    public MemberResponse changeRole(Long id, MemberRoleUpdateRequest request, Long requesterId) {
        if (id.equals(requesterId)) {
            throw new BusinessException(ErrorCode.SELF_ROLE_CHANGE);
        }
        Member member = findModifiable(id, request.version());
        if (member.getRole() != request.role()) {
            member.changeRole(request.role());
            // flush가 회원 row를 잠근 뒤에 폐기해야 동시에 발급된 token까지 폐기된다.
            memberRepository.flush();
            refreshTokenService.revokeAllByMember(id);
        }
        return MemberResponse.from(member);
    }

    @Transactional
    public MemberResponse deactivate(Long id) {
        Member member = find(id);
        member.deactivate();
        // flush가 회원 row를 잠근 뒤에 폐기해야 동시에 발급된 token까지 폐기된다.
        memberRepository.flush();
        refreshTokenService.revokeAllByMember(id);
        return MemberResponse.from(member);
    }

    @Transactional
    public MemberResponse reactivate(Long id) {
        Member member = find(id);
        member.reactivate();
        memberRepository.flush();
        return MemberResponse.from(member);
    }

    private Member find(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private Member findModifiable(Long id, long version) {
        Member member = find(id);
        if (member.getStatus() == MemberStatus.DEACTIVATED) {
            throw new BusinessException(ErrorCode.MEMBER_DEACTIVATED);
        }
        // 조회 이후 다른 요청이 먼저 변경했으면 덮어쓰지 않는다.
        if (member.getVersion() != version) {
            throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);
        }
        return member;
    }

    // 존재 확인 이후 같은 email이 동시에 저장되면 unique constraint에서 걸린다.
    private Member save(Member member) {
        try {
            return memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && EMAIL_UNIQUE_CONSTRAINT.equals(violation.getConstraintName())) {
                throw new BusinessException(ErrorCode.CONFLICT);
            }
            throw exception;
        }
    }
}
