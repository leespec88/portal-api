package com.example.portal.member.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.portal.global.config.SecurityConfig;
import com.example.portal.member.service.MemberService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(MemberController.class)
@Import(SecurityConfig.class)
class MemberControllerBoundaryTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberService memberService;

    private final RequestPostProcessor admin = user("admin").roles("ADMIN");

    // 공백, 전각 공백, 누락
    @ParameterizedTest
    @ValueSource(strings = {
        "{\"name\":\"   \",\"version\":0}", "{\"name\":\"\\u3000\",\"version\":0}", "{\"version\":0}"})
    void blankNameReturns400(String body) throws Exception {
        mockMvc.perform(updateRequest(body).with(admin).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"));
        verifyNoInteractions(memberService);
    }

    @Test
    void missingVersionReturns400() throws Exception {
        mockMvc.perform(updateRequest("{\"name\":\"after\"}").with(admin).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("version"));
        verifyNoInteractions(memberService);
    }

    @Test
    void tooLargePageReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/members").param("page", "100000000").param("size", "100").with(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("page"));
        verifyNoInteractions(memberService);
    }

    @Test
    void concurrentUpdateReturns409() throws Exception {
        given(memberService.update(eq(1L), any())).willThrow(new OptimisticLockingFailureException("stale"));

        mockMvc.perform(updateRequest("{\"name\":\"after\",\"version\":0}").with(admin).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
    }

    @Test
    void anonymousWriteReturns401() throws Exception {
        mockMvc.perform(updateRequest("{\"name\":\"after\",\"version\":0}").with(csrf()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/members/1").with(csrf()))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(memberService);
    }

    @Test
    void nonAdminWriteReturns403() throws Exception {
        mockMvc.perform(updateRequest("{\"name\":\"after\",\"version\":0}").with(user("tester")).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/members/1").with(user("tester")).with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(memberService);
    }

    private MockHttpServletRequestBuilder updateRequest(String body) {
        return put("/api/v1/members/1").contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
