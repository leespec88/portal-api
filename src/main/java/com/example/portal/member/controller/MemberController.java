package com.example.portal.member.controller;

import com.example.portal.global.response.ApiResponse;
import com.example.portal.member.dto.MemberCreateRequest;
import com.example.portal.member.dto.MemberPageResponse;
import com.example.portal.member.dto.MemberResponse;
import com.example.portal.member.dto.MemberRoleUpdateRequest;
import com.example.portal.member.dto.MemberUpdateRequest;
import com.example.portal.member.service.MemberService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
public class MemberController {

    private static final int MAX_PAGE_SIZE = 100;
    // offset(page * size)이 int 범위를 넘지 않는 상한
    private static final int MAX_PAGE = Integer.MAX_VALUE / MAX_PAGE_SIZE;

    private final MemberService memberService;

    @PostMapping
    public ResponseEntity<ApiResponse<MemberResponse>> create(@Valid @RequestBody MemberCreateRequest request) {
        MemberResponse response = memberService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/members/" + response.id()))
                .body(ApiResponse.of(response));
    }

    @GetMapping("/{id}")
    public ApiResponse<MemberResponse> get(@PathVariable("id") Long id) {
        return ApiResponse.of(memberService.get(id));
    }

    @GetMapping
    public ApiResponse<MemberPageResponse> getPage(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        return ApiResponse.of(memberService.getPage(page, size));
    }

    @PutMapping("/{id}")
    public ApiResponse<MemberResponse> update(
            @PathVariable("id") Long id, @Valid @RequestBody MemberUpdateRequest request) {
        return ApiResponse.of(memberService.update(id, request));
    }

    @PutMapping("/{id}/role")
    public ApiResponse<MemberResponse> changeRole(
            @PathVariable("id") Long id,
            @Valid @RequestBody MemberRoleUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of(memberService.changeRole(id, request, Long.valueOf(jwt.getSubject())));
    }

    @PostMapping("/{id}/reactivate")
    public ApiResponse<MemberResponse> reactivate(@PathVariable("id") Long id) {
        return ApiResponse.of(memberService.reactivate(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<MemberResponse> deactivate(@PathVariable("id") Long id) {
        return ApiResponse.of(memberService.deactivate(id));
    }
}
