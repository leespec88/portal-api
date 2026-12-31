package com.example.portal.member.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.portal.global.config.SecurityConfig;
import com.example.portal.global.error.BusinessException;
import com.example.portal.global.error.ErrorCode;
import com.example.portal.member.domain.MemberRole;
import com.example.portal.member.domain.MemberStatus;
import com.example.portal.member.dto.MemberResponse;
import com.example.portal.member.service.MemberService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(MemberController.class)
@Import(SecurityConfig.class)
class MemberControllerTest {

    private static final String VALID_BODY =
            "{\"email\":\"tester@example.com\",\"password\":\"password-1234\",\"name\":\"tester\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberService memberService;

    private final RequestPostProcessor admin = user("admin").roles("ADMIN");

    @Test
    void createReturns201WithLocationAndWithoutPassword() throws Exception {
        given(memberService.create(any())).willReturn(new MemberResponse(
                1L, "tester@example.com", "tester", MemberStatus.ACTIVE, MemberRole.USER, Instant.now(), Instant.now(), 0L));

        mockMvc.perform(createRequest(VALID_BODY).with(admin))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/members/1"))
                .andExpect(jsonPath("$.data.email").value("tester@example.com"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    }

    @Test
    void invalidBodyReturns400() throws Exception {
        String body = "{\"email\":\"wrong\",\"password\":\"비밀번호비밀번호비밀번호\",\"name\":\"\"}";

        mockMvc.perform(createRequest(body).with(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'email')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'password')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'name')]").exists());
        verifyNoInteractions(memberService);
    }

    @Test
    void tooLargePageSizeReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/members").param("size", "101").with(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    @Test
    void unknownMemberReturns404() throws Exception {
        given(memberService.get(99L)).willThrow(new BusinessException(ErrorCode.NOT_FOUND));

        mockMvc.perform(get("/api/v1/members/99").with(admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void anonymousReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/members"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminReturns403() throws Exception {
        mockMvc.perform(get("/api/v1/members").with(user("tester")))
                .andExpect(status().isForbidden());
        mockMvc.perform(createRequest(VALID_BODY).with(user("tester")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(memberService);
    }

    @Test
    void reactivateReturns200() throws Exception {
        given(memberService.reactivate(1L)).willReturn(new MemberResponse(
                1L, "tester@example.com", "tester", MemberStatus.ACTIVE, MemberRole.USER, Instant.now(), Instant.now(), 0L));

        mockMvc.perform(post("/api/v1/members/1/reactivate").with(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void nonAdminReactivateReturns403() throws Exception {
        mockMvc.perform(post("/api/v1/members/1/reactivate").with(user("tester")).with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(memberService);
    }

    @Test
    void updateDeactivatedMemberReturns409() throws Exception {
        given(memberService.update(eq(1L), any()))
                .willThrow(new BusinessException(ErrorCode.MEMBER_DEACTIVATED));

        mockMvc.perform(put("/api/v1/members/1").with(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"after\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_DEACTIVATED"));
    }

    private MockHttpServletRequestBuilder createRequest(String body) {
        return post("/api/v1/members").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
