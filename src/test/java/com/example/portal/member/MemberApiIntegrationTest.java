package com.example.portal.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.portal.TestcontainersConfiguration;
import com.example.portal.member.domain.Member;
import com.example.portal.member.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class MemberApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final RequestPostProcessor admin = user("admin").roles("ADMIN");

    @Test
    void createReadUpdateDeactivate() throws Exception {
        String body = "{\"email\":\"flow@example.com\",\"password\":\"password-1234\",\"name\":\"before\"}";
        String location = mockMvc.perform(write(post("/api/v1/members"), body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        Member saved = memberRepository.findAll().stream()
                .filter(member -> member.getEmail().equals("flow@example.com"))
                .findFirst().orElseThrow();
        assertThat(passwordEncoder.matches("password-1234", saved.getPasswordHash())).isTrue();

        mockMvc.perform(write(post("/api/v1/members"), body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        mockMvc.perform(get(location).with(admin))
                .andExpect(jsonPath("$.data.name").value("before"));
        mockMvc.perform(write(put(location), "{\"name\":\"after\",\"version\":0}"))
                .andExpect(jsonPath("$.data.name").value("after"));
        mockMvc.perform(delete(location).with(admin).with(csrf()))
                .andExpect(jsonPath("$.data.status").value("DEACTIVATED"));
        mockMvc.perform(get("/api/v1/members").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    void deactivatedMemberCanBeUpdatedOnlyAfterReactivation() throws Exception {
        String body = "{\"email\":\"reactivate@example.com\",\"password\":\"password-1234\",\"name\":\"before\"}";
        String location = mockMvc.perform(write(post("/api/v1/members"), body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        mockMvc.perform(delete(location).with(admin).with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(write(put(location), "{\"name\":\"after\",\"version\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_DEACTIVATED"));
        mockMvc.perform(post(location + "/reactivate").with(admin).with(csrf()))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        mockMvc.perform(write(put(location), "{\"name\":\"after\",\"version\":2}"))
                .andExpect(jsonPath("$.data.name").value("after"));
    }

    @Test
    void staleVersionUpdateIsRejected() throws Exception {
        String body = "{\"email\":\"version@example.com\",\"password\":\"password-1234\",\"name\":\"before\"}";
        String location = mockMvc.perform(write(post("/api/v1/members"), body))
                .andExpect(jsonPath("$.data.version").value(0))
                .andReturn().getResponse().getHeader("Location");

        mockMvc.perform(write(put(location), "{\"name\":\"first\",\"version\":0}"))
                .andExpect(jsonPath("$.data.version").value(1));
        mockMvc.perform(write(put(location), "{\"name\":\"second\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
        mockMvc.perform(get(location).with(admin))
                .andExpect(jsonPath("$.data.name").value("first"));
    }

    @Test
    void constraintViolationDoesNotExposeColumnValues(CapturedOutput output) {
        memberRepository.saveAndFlush(Member.create("leak@example.com", "secret-hash", "first"));

        assertThatThrownBy(() ->
                memberRepository.saveAndFlush(Member.create("leak@example.com", "secret-hash", "second")))
                .satisfies(exception -> assertThat(exception).hasStackTraceContaining("uk_tb_members_email"))
                .satisfies(exception -> assertThat(exception.getMessage()).doesNotContain("leak@example.com"));
        assertThat(output).doesNotContain("leak@example.com", "secret-hash");
    }

    @Test
    void apiDocsIncludeMemberApi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/members']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/members/{id}']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/members/{id}/reactivate'].post").exists());
    }

    private MockHttpServletRequestBuilder write(MockHttpServletRequestBuilder request, String body) {
        return request.with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
