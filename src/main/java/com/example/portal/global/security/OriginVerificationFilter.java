package com.example.portal.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

// cookie로 인증하는 API의 CSRF 방어. 허용한 Origin이 아니면 거부한다.
public class OriginVerificationFilter extends OncePerRequestFilter {

    private final RequestMatcher protectedRequests;
    private final List<String> allowedOrigins;
    private final AccessDeniedHandler accessDeniedHandler;

    public OriginVerificationFilter(
            RequestMatcher protectedRequests,
            List<String> allowedOrigins,
            AccessDeniedHandler accessDeniedHandler) {
        this.protectedRequests = protectedRequests;
        this.allowedOrigins = List.copyOf(allowedOrigins);
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (protectedRequests.matches(request) && (origin == null || !allowedOrigins.contains(origin))) {
            accessDeniedHandler.handle(request, response, new AccessDeniedException("Origin not allowed"));
            return;
        }
        filterChain.doFilter(request, response);
    }
}
