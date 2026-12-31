package com.example.portal.auth.service;

import com.example.portal.auth.domain.RefreshToken;
import com.example.portal.auth.repository.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    // 저장하고 원문을 반환한다. 원문은 이 반환값으로만 전달된다.
    @Transactional
    public String issue(Long memberId, UUID familyId, Instant expiresAt) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokenRepository.save(RefreshToken.create(memberId, familyId, hash(token), expiresAt));
        return token;
    }

    @Transactional(readOnly = true)
    public Optional<Long> findMemberId(String token) {
        return refreshTokenRepository.findMemberIdByTokenHash(hash(token));
    }

    @Transactional(readOnly = true)
    public Optional<RefreshToken> find(String token) {
        return refreshTokenRepository.findByTokenHash(hash(token));
    }

    @Transactional
    public void revokeFamily(UUID familyId) {
        refreshTokenRepository.revokeByFamilyId(familyId, Instant.now());
    }

    @Transactional
    public void revokeAllByMember(Long memberId) {
        refreshTokenRepository.revokeByMemberId(memberId, Instant.now());
    }

    // 256 bit 난수이므로 salt나 느린 해시 없이 SHA-256으로 충분하다.
    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
