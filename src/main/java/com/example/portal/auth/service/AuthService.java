package com.example.portal.auth.service;

import com.example.portal.auth.domain.RefreshToken;
import com.example.portal.auth.dto.LoginRequest;
import com.example.portal.global.error.BusinessException;
import com.example.portal.global.error.ErrorCode;
import com.example.portal.global.security.JwtProperties;
import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberStatus;
import com.example.portal.member.repository.MemberCredential;
import com.example.portal.member.repository.MemberRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class AuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenService refreshTokenService;
    private final JwtProperties properties;
    // 없는 email도 같은 비용의 비교를 거치게 해 응답 시간으로 가입 여부가 드러나지 않게 한다.
    private final String dummyPasswordHash;

    public AuthService(
            MemberRepository memberRepository,
            PasswordEncoder passwordEncoder,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenService refreshTokenService,
            JwtProperties properties) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
        this.refreshTokenService = refreshTokenService;
        this.properties = properties;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public IssuedTokens login(LoginRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        Optional<MemberCredential> credential = memberRepository.findCredentialByEmail(email);
        boolean matches = passwordEncoder.matches(
                request.password(), credential.map(MemberCredential::passwordHash).orElse(dummyPasswordHash));
        if (credential.isEmpty() || !matches) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        Member member = memberRepository.findByIdForUpdate(credential.get().id())
                .filter(this::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));
        return issue(member, UUID.randomUUID(), Instant.now().plus(properties.refreshTokenTtl()));
    }

    // 재사용을 감지해 예외를 던져도 폐기는 commit해야 한다.
    @Transactional(noRollbackFor = BusinessException.class)
    public IssuedTokens refresh(String refreshToken) {
        Member member = lockOwner(refreshToken).orElseThrow(this::invalidRefreshToken);
        // 잠근 뒤에 읽어야 동시 갱신의 결과가 보인다.
        RefreshToken token = refreshTokenService.find(refreshToken).orElseThrow(this::invalidRefreshToken);
        Instant now = Instant.now();
        if (token.isRevoked()) {
            refreshTokenService.revokeFamily(token.getFamilyId());
            log.warn("폐기된 refresh token이 다시 사용되었습니다. memberId={}", member.getId());
            throw invalidRefreshToken();
        }
        if (token.isExpired(now) || !isActive(member)) {
            throw invalidRefreshToken();
        }
        token.revoke(now);
        // 만료 시각을 승계해 로그인 유지 기간이 늘어나지 않게 한다.
        return issue(member, token.getFamilyId(), token.getExpiresAt());
    }

    @Transactional
    public void logout(String refreshToken) {
        if (lockOwner(refreshToken).isEmpty()) {
            return;
        }
        refreshTokenService.find(refreshToken)
                .ifPresent(token -> refreshTokenService.revokeFamily(token.getFamilyId()));
    }

    private Optional<Member> lockOwner(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return Optional.empty();
        }
        return refreshTokenService.findMemberId(refreshToken).flatMap(memberRepository::findByIdForUpdate);
    }

    private IssuedTokens issue(Member member, UUID familyId, Instant refreshTokenExpiresAt) {
        return new IssuedTokens(
                accessTokenIssuer.issue(member),
                properties.accessTokenTtl(),
                refreshTokenService.issue(member.getId(), familyId, refreshTokenExpiresAt),
                refreshTokenExpiresAt);
    }

    private boolean isActive(Member member) {
        return member.getStatus() == MemberStatus.ACTIVE;
    }

    private BusinessException invalidRefreshToken() {
        return new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
    }
}
