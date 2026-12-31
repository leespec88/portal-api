package com.example.portal.member.service;

import com.example.portal.global.error.BusinessException;
import com.example.portal.global.error.ErrorCode;
import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberStatus;
import com.example.portal.member.dto.MemberCreateRequest;
import com.example.portal.member.dto.MemberPageResponse;
import com.example.portal.member.dto.MemberResponse;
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

    @Transactional
    public MemberResponse create(MemberCreateRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.CONFLICT);
        }
        Member member = Member.create(email, passwordEncoder.encode(request.password()), request.name());
        return MemberResponse.from(save(member));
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
        Member member = find(id);
        if (member.getStatus() == MemberStatus.DEACTIVATED) {
            throw new BusinessException(ErrorCode.MEMBER_DEACTIVATED);
        }
        // 조회 이후 다른 요청이 먼저 변경했으면 덮어쓰지 않는다.
        if (member.getVersion() != request.version()) {
            throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);
        }
        member.changeName(request.name());
        // 응답의 updatedAt이 갱신된 값이 되도록 먼저 flush한다.
        memberRepository.flush();
        return MemberResponse.from(member);
    }

    @Transactional
    public MemberResponse deactivate(Long id) {
        Member member = find(id);
        member.deactivate();
        memberRepository.flush();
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
