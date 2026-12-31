package com.example.portal.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.portal.TestcontainersConfiguration;
import com.example.portal.auth.dto.LoginRequest;
import com.example.portal.auth.service.AuthService;
import com.example.portal.global.error.BusinessException;
import com.example.portal.member.domain.Member;
import com.example.portal.member.domain.MemberRole;
import com.example.portal.member.repository.MemberRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class AuthApiIntegrationTest {

    private static final String PASSWORD = "password-1234";
    private static final String ORIGIN = "http://localhost:3000";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void loginCallApiRefreshAndLogout(CapturedOutput output) throws Exception {
        Member admin = saveMember(MemberRole.ADMIN);
        MvcResult login = login(admin.getEmail(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andReturn();
        Cookie first = refreshCookie(login);
        assertThat(first.isHttpOnly()).isTrue();
        assertThat(first.getSecure()).isTrue();
        assertThat(first.getPath()).isEqualTo("/api/v1/auth");
        assertThat(login.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("SameSite=Strict");

        mockMvc.perform(get("/api/v1/members").header(HttpHeaders.AUTHORIZATION, bearer(login)))
                .andExpect(status().isOk());

        MvcResult refreshed = refresh(first).andExpect(status().isOk()).andReturn();
        Cookie second = refreshCookie(refreshed);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        mockMvc.perform(post("/api/v1/auth/logout").header(HttpHeaders.ORIGIN, ORIGIN).cookie(second))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("Max-Age=0")));
        refresh(second).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        assertThat(output).doesNotContain(PASSWORD, first.getValue(), second.getValue(), accessToken(login));
    }

    @Test
    void storesOnlyTokenHash() throws Exception {
        Member member = saveMember(MemberRole.USER);
        Cookie cookie = refreshCookie(login(member.getEmail(), PASSWORD).andReturn());

        List<String> hashes = jdbcTemplate.queryForList(
                "SELECT token_hash FROM tb_refresh_tokens WHERE member_id = ?", String.class, member.getId());

        assertThat(hashes).singleElement().asString().hasSize(64).isNotEqualTo(cookie.getValue());
    }

    @Test
    void loginFailuresAreIndistinguishable() throws Exception {
        Member active = saveMember(MemberRole.USER);
        Member deactivated = saveMember(MemberRole.USER);
        deactivated.deactivate();
        memberRepository.saveAndFlush(deactivated);

        for (String[] attempt : new String[][] {
                {"nobody@example.com", PASSWORD},
                {active.getEmail(), "wrong-password"},
                {deactivated.getEmail(), PASSWORD}}) {
            login(attempt[0], attempt[1])
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
        }
    }

    @Test
    void invalidAccessTokensAreRejected() throws Exception {
        Member admin = saveMember(MemberRole.ADMIN);
        String valid = accessToken(login(admin.getEmail(), PASSWORD).andReturn());
        Instant now = Instant.now();
        String expired = token("portal-api", now.minusSeconds(120), now.minusSeconds(1));
        String otherIssuer = token("other", now, now.plusSeconds(60));
        String tampered = valid.substring(0, valid.lastIndexOf('.') + 1) + "a".repeat(43);

        for (String token : List.of(expired, otherIssuer, tampered)) {
            mockMvc.perform(get("/api/v1/members").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
        // 만료된 token이 header에 남아 있어도 로그인은 가능해야 한다.
        mockMvc.perform(post("/api/v1/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(admin.getEmail(), PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void reusedTokenRevokesOnlyThatLogin() throws Exception {
        Member member = saveMember(MemberRole.USER);
        Cookie first = refreshCookie(login(member.getEmail(), PASSWORD).andReturn());
        Cookie otherLogin = refreshCookie(login(member.getEmail(), PASSWORD).andReturn());
        Cookie second = refreshCookie(refresh(first).andReturn());

        refresh(first).andExpect(status().isUnauthorized());
        refresh(second).andExpect(status().isUnauthorized());
        refresh(otherLogin).andExpect(status().isOk());
    }

    @Test
    void concurrentRefreshIsTreatedAsReuse() throws Exception {
        Member member = saveMember(MemberRole.USER);
        String token = authService.login(new LoginRequest(member.getEmail(), PASSWORD)).refreshToken();
        CountDownLatch start = new CountDownLatch(1);

        int succeeded = 0;
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> results = java.util.stream.IntStream.range(0, 2)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        try {
                            authService.refresh(token);
                            return true;
                        } catch (BusinessException exception) {
                            return false;
                        }
                    }))
                    .toList();
            start.countDown();
            for (Future<Boolean> result : results) {
                succeeded += result.get() ? 1 : 0;
            }
        }

        assertThat(succeeded).isEqualTo(1);
        assertThat(activeTokenCount(member.getId())).isZero();
    }

    @Test
    void rotationKeepsOriginalExpiry() throws Exception {
        Member member = saveMember(MemberRole.USER);
        refresh(refreshCookie(login(member.getEmail(), PASSWORD).andReturn())).andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT expires_at) FROM tb_refresh_tokens WHERE member_id = ?",
                Integer.class, member.getId())).isEqualTo(1);
    }

    @Test
    void expiredRefreshTokenIsRejected() throws Exception {
        Member member = saveMember(MemberRole.USER);
        Cookie cookie = refreshCookie(login(member.getEmail(), PASSWORD).andReturn());
        jdbcTemplate.update(
                "UPDATE tb_refresh_tokens SET expires_at = now() - interval '1 second' WHERE member_id = ?",
                member.getId());

        refresh(cookie).andExpect(status().isUnauthorized());
    }

    @Test
    void deactivationRevokesRefreshTokens() throws Exception {
        String admin = bearer(login(saveMember(MemberRole.ADMIN).getEmail(), PASSWORD).andReturn());
        Member member = saveMember(MemberRole.USER);
        Cookie cookie = refreshCookie(login(member.getEmail(), PASSWORD).andReturn());

        mockMvc.perform(delete("/api/v1/members/" + member.getId()).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk());

        assertThat(activeTokenCount(member.getId())).isZero();
        refresh(cookie).andExpect(status().isUnauthorized());
    }

    @Test
    void roleChangeRevokesRefreshTokens() throws Exception {
        Member adminMember = saveMember(MemberRole.ADMIN);
        String admin = bearer(login(adminMember.getEmail(), PASSWORD).andReturn());
        Member member = saveMember(MemberRole.USER);
        Cookie cookie = refreshCookie(login(member.getEmail(), PASSWORD).andReturn());

        changeRole(admin, member.getId(), "ADMIN", 0)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.version").value(1));
        refresh(cookie).andExpect(status().isUnauthorized());

        changeRole(admin, member.getId(), "USER", 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
        changeRole(admin, adminMember.getId(), "USER", 0)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SELF_ROLE_CHANGE"));
    }

    @Test
    void userCannotCallMemberApi() throws Exception {
        String user = bearer(login(saveMember(MemberRole.USER).getEmail(), PASSWORD).andReturn());

        mockMvc.perform(get("/api/v1/members").header(HttpHeaders.AUTHORIZATION, user))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void cookieApisRequireAllowedOrigin() throws Exception {
        Member member = saveMember(MemberRole.USER);
        Cookie cookie = refreshCookie(login(member.getEmail(), PASSWORD).andReturn());

        for (String path : List.of("/api/v1/auth/refresh", "/api/v1/auth/logout")) {
            mockMvc.perform(post(path).cookie(cookie))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
            mockMvc.perform(post(path).header(HttpHeaders.ORIGIN, "https://evil.example").cookie(cookie))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        refresh(cookie).andExpect(status().isOk());
    }

    @Test
    void corsAllowsOnlyConfiguredOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/members")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
        mockMvc.perform(options("/api/v1/members")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void apiDocsIncludeAuthApiAndBearerScheme() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/refresh'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/members/{id}/role'].put.parameters.length()").value(1));
    }

    private Member saveMember(MemberRole role) {
        Member member = Member.create(
                UUID.randomUUID() + "@example.com", passwordEncoder.encode(PASSWORD), "tester");
        member.changeRole(role);
        return memberRepository.saveAndFlush(member);
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(email, password)));
    }

    private String loginBody(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh").header(HttpHeaders.ORIGIN, ORIGIN).cookie(cookie));
    }

    private ResultActions changeRole(String authorization, Long id, String role, long version) throws Exception {
        return mockMvc.perform(put("/api/v1/members/" + id + "/role")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"%s\",\"version\":%d}".formatted(role, version)));
    }

    private Cookie refreshCookie(MvcResult result) {
        return result.getResponse().getCookie("refresh_token");
    }

    private String accessToken(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.accessToken");
    }

    private String bearer(MvcResult result) throws Exception {
        return "Bearer " + accessToken(result);
    }

    private String token(String issuer, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("1")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("roles", List.of("ADMIN"))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private int activeTokenCount(Long memberId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_refresh_tokens WHERE member_id = ? AND revoked_at IS NULL",
                Integer.class, memberId);
    }
}
