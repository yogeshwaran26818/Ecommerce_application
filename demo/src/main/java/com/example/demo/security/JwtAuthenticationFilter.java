package com.example.demo.security;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtTokenService;
    private final TokenBlacklistService tokenBlacklistService;
    private final SecurityAuditService securityAuditService;
    // Feature flag: when false, authentication is disabled for testing purposes
    private final boolean authEnabled;

    public JwtAuthenticationFilter(JwtTokenService jwtTokenService, TokenBlacklistService tokenBlacklistService,
            SecurityAuditService securityAuditService,
            @Value("${security.auth.enabled:true}") boolean authEnabled) {
        this.jwtTokenService = jwtTokenService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.securityAuditService = securityAuditService;
        this.authEnabled = authEnabled;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // AUTH CONTROL: Check feature flag. If disabled, skip authentication and grant full access.
        if (!authEnabled) {
            // AUTH CONTROL: When auth is disabled, seed the context with all app roles so method security stays open.
            // This is useful for OWASP ZAP testing and other security scanning tools.
            UsernamePasswordAuthenticationToken anonymousAuth = new UsernamePasswordAuthenticationToken(
                    "anonymous",
                    null,
                    List.of(
                        new SimpleGrantedAuthority("ROLE_CUSTOMER"),
                        new SimpleGrantedAuthority("ROLE_ADMIN"),
                        new SimpleGrantedAuthority("ROLE_USER"),
                        new SimpleGrantedAuthority("ROLE_VENDOR")
                    ));
            SecurityContextHolder.getContext().setAuthentication(anonymousAuth);
            filterChain.doFilter(request, response);
            return;
        }

        String authorizationHeader = request.getHeader("Authorization");

        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7).trim();
            boolean valid = !token.isEmpty() && jwtTokenService.isTokenValid(token);
            boolean blacklisted = valid && tokenBlacklistService.isBlacklisted(token);

            if (valid && !blacklisted) {
                JwtPrincipal principal = jwtTokenService.getPrincipal(token);
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                securityAuditService.authFailure(request, blacklisted ? "Token blacklisted" : "Invalid bearer token");
            }
        }

        filterChain.doFilter(request, response);
    }
}
