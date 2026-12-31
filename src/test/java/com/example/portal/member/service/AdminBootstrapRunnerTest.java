package com.example.portal.member.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock
    private MemberService memberService;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void doesNothingWhenNotConfigured() {
        run("", "");

        verifyNoInteractions(memberService);
    }

    @Test
    void createsAdminWhenConfigured() {
        run("admin@example.com", "password-1234");

        verify(memberService).createAdminIfAbsent(any());
    }

    @Test
    void invalidSettingFailsWithoutExposingValues() {
        assertThatThrownBy(() -> run("admin@example.com", "short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("password")
                .hasMessageNotContaining("short")
                .hasMessageNotContaining("admin@example.com");
        verifyNoInteractions(memberService);
    }

    private void run(String email, String password) {
        new AdminBootstrapRunner(memberService, validator, email, password)
                .run(new DefaultApplicationArguments());
    }
}
