package com.example.portal.member.service;

import com.example.portal.member.dto.MemberCreateRequest;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final String ADMIN_NAME = "관리자";

    private final MemberService memberService;
    private final Validator validator;
    private final String email;
    private final String password;

    public AdminBootstrapRunner(
            MemberService memberService,
            Validator validator,
            @Value("${portal.bootstrap-admin.email:}") String email,
            @Value("${portal.bootstrap-admin.password:}") String password) {
        this.memberService = memberService;
        this.validator = validator;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) {
            return;
        }
        MemberCreateRequest request = new MemberCreateRequest(email, password, ADMIN_NAME);
        // 값은 개인정보이므로 위반한 필드명만 알린다.
        var invalidFields = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .distinct()
                .sorted()
                .toList();
        if (!invalidFields.isEmpty()) {
            throw new IllegalStateException("최초 관리자 설정이 올바르지 않습니다: " + invalidFields);
        }
        if (memberService.createAdminIfAbsent(request)) {
            log.info("최초 관리자 계정을 생성했습니다.");
        }
    }
}
