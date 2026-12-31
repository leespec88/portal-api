package com.example.portal.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.portal.auth.dto.LoginRequest;
import com.example.portal.global.error.BusinessException;
import com.example.portal.global.error.ErrorCode;
import com.example.portal.global.security.JwtProperties;
import com.example.portal.member.repository.MemberRepository;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AccessTokenIssuer accessTokenIssuer;

    @Mock
    private RefreshTokenService refreshTokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        given(passwordEncoder.encode(any())).willReturn("dummy-hash");
        authService = new AuthService(memberRepository, passwordEncoder, accessTokenIssuer, refreshTokenService,
                new JwtProperties("x".repeat(32), "portal-api", Duration.ofMinutes(15), Duration.ofDays(14)));
    }

    @Test
    void unknownEmailStillComparesPassword() {
        given(memberRepository.findCredentialByEmail("nobody@example.com")).willReturn(Optional.empty());

        assertErrorCode(() -> authService.login(new LoginRequest("Nobody@Example.com", "password-1234")),
                ErrorCode.LOGIN_FAILED);
        verify(passwordEncoder).matches("password-1234", "dummy-hash");
        verifyNoInteractions(accessTokenIssuer, refreshTokenService);
    }

    @Test
    void missingRefreshTokenIsRejected() {
        assertErrorCode(() -> authService.refresh(null), ErrorCode.INVALID_REFRESH_TOKEN);
        assertErrorCode(() -> authService.refresh(" "), ErrorCode.INVALID_REFRESH_TOKEN);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void logoutWithoutTokenDoesNothing() {
        authService.logout(null);

        verifyNoInteractions(refreshTokenService);
    }

    private void assertErrorCode(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> org.assertj.core.api.Assertions.assertThat(exception.errorCode())
                                .isEqualTo(errorCode));
    }
}
