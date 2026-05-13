package com.example.demo.security;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class SecurityAuditService {

    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("audit.security");

    public void authFailure(HttpServletRequest request, String reason) {
        AUDIT_LOG.warn("event=AUTH_FAILURE method={} path={} ip={} userId={} role={} reason={}",
                request.getMethod(),
                request.getRequestURI(),
                resolveClientIp(request),
                currentUserId(),
                currentRole(),
                sanitize(reason));
    }

    public void accessDenied(HttpServletRequest request, String reason) {
        AUDIT_LOG.warn("event=ACCESS_DENIED method={} path={} ip={} userId={} role={} reason={}",
                request.getMethod(),
                request.getRequestURI(),
                resolveClientIp(request),
                currentUserId(),
                currentRole(),
                sanitize(reason));
    }

    public void throttled(HttpServletRequest request, String policy, long retryAfterSeconds) {
        AUDIT_LOG.warn("event=RATE_LIMITED method={} path={} ip={} userId={} role={} policy={} retryAfterSeconds={}",
                request.getMethod(),
                request.getRequestURI(),
                resolveClientIp(request),
                currentUserId(),
                currentRole(),
                sanitize(policy),
                retryAfterSeconds);
    }

    public void appDenied(HttpServletRequest request, int status, String reason) {
        if (status == 403 || status == 404) {
            AUDIT_LOG.warn("event=APP_DENIED method={} path={} ip={} userId={} role={} status={} reason={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    resolveClientIp(request),
                    currentUserId(),
                    currentRole(),
                    status,
                    sanitize(reason));
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }

        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }

        return request.getRemoteAddr();
    }

    private String currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof JwtPrincipal principal) {
            return String.valueOf(principal.userId());
        }
        return "anonymous";
    }

    private String currentRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof JwtPrincipal principal) {
            return principal.role().name();
        }
        return "ANONYMOUS";
    }

    private String sanitize(String value) {
        if (value == null || value.isBlank()) {
            return "n/a";
        }
        return value.replaceAll("[\\r\\n\\t]+", " ").trim();
    }
}
