package com.jobportal.config;

import com.jobportal.repository.UserRepository;
import com.jobportal.util.AuditLogUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

@Component
@Order(3) // After security filters but before controllers
public class AuditLoggingFilter extends OncePerRequestFilter {
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT");
    private static final Logger logger = LoggerFactory.getLogger(AuditLoggingFilter.class);
    
    // Pattern for validating IP addresses (IPv4 and IPv6)
    // IPv4: standard dotted decimal notation
    // IPv6: supports full and compressed notation (e.g., 2001:db8::1, ::1)
    private static final Pattern IP_PATTERN = Pattern.compile(
        "^(([0-9]|[1-9][0-9]|1[0-9]{2}|2[0-4][0-9]|25[0-5])\\.){3}([0-9]|[1-9][0-9]|1[0-9]{2}|2[0-4][0-9]|25[0-5])$|" +
        "^(([0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}|([0-9a-fA-F]{1,4}:){1,7}:|([0-9a-fA-F]{1,4}:){1,6}:[0-9a-fA-F]{1,4}|([0-9a-fA-F]{1,4}:){1,5}(:[0-9a-fA-F]{1,4}){1,2}|([0-9a-fA-F]{1,4}:){1,4}(:[0-9a-fA-F]{1,4}){1,3}|([0-9a-fA-F]{1,4}:){1,3}(:[0-9a-fA-F]{1,4}){1,4}|([0-9a-fA-F]{1,4}:){1,2}(:[0-9a-fA-F]{1,4}){1,5}|[0-9a-fA-F]{1,4}:((:[0-9a-fA-F]{1,4}){1,6})|:((:[0-9a-fA-F]{1,4}){1,7}|:))$"
    );
    
    @Autowired
    private UserRepository userRepository;
    
    @Value("${audit.logging.enabled:true}")
    private boolean auditLoggingEnabled;
    
    @Value("${audit.logging.retention.days:90}")
    private int retentionDays;
    
    @Value("${server.trusted-proxy.enabled:false}")
    private boolean trustedProxyEnabled;
    
    // List of sensitive endpoints that should be logged
    private static final List<String> SENSITIVE_PATHS = Arrays.asList(
        "/api/auth/login",
        "/api/users",
        "/api/users/profile",
        "/api/jobs",
        "/api/applications"
    );
    
    /**
     * Startup validation to log IP resolution mode and warn about potential misconfigurations.
     */
    @PostConstruct
    public void validateConfiguration() {
        if (trustedProxyEnabled) {
            logger.info("Trusted proxy mode ENABLED - IP resolution will use X-Forwarded-For/X-Real-IP headers. " +
                       "Ensure your application is behind a trusted reverse proxy/load balancer.");
        } else {
            logger.info("Trusted proxy mode DISABLED - IP resolution will always use request.getRemoteAddr() " +
                       "to prevent IP spoofing attacks. Enable server.trusted-proxy.enabled=true if behind a trusted proxy.");
        }
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, 
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();
        
        // Log sensitive operations
        if (isSensitiveOperation(path, method)) {
            String username = getCurrentUsername(request);
            // Check consent before logging
            if (AuditLogUtil.hasAuditLoggingConsent(username, userRepository, auditLoggingEnabled)) {
                Long userId = AuditLogUtil.getUserIdFromSecurityContext(userRepository);
                String ipAddress = getClientIpAddress(request);
                
                // Set retention metadata in MDC
                AuditLogUtil.setRetentionMetadata(retentionDays);
                
                // Log with pseudonymized user ID instead of username
                String userIdentifier = userId != null ? String.valueOf(userId) : "anonymous";
                auditLogger.info("AUDIT: {} {} | User: {} | IP: {} | Timestamp: {}", 
                    method, path, userIdentifier, ipAddress, LocalDateTime.now());
                
                // Clear MDC after logging
                AuditLogUtil.clearRetentionMetadata();
            }
        }
        
        filterChain.doFilter(request, response);
        
        // Log response status for sensitive operations
        if (isSensitiveOperation(path, method)) {
            String username = getCurrentUsername(request);
            // Check consent before logging
            if (AuditLogUtil.hasAuditLoggingConsent(username, userRepository, auditLoggingEnabled)) {
                Long userId = AuditLogUtil.getUserIdFromSecurityContext(userRepository);
                
                // Set retention metadata in MDC
                AuditLogUtil.setRetentionMetadata(retentionDays);
                
                // Log with pseudonymized user ID instead of username
                String userIdentifier = userId != null ? String.valueOf(userId) : "anonymous";
                auditLogger.info("AUDIT_RESPONSE: {} {} | Status: {} | User: {} | Timestamp: {}", 
                    method, path, response.getStatus(), userIdentifier, LocalDateTime.now());
                
                // Clear MDC after logging
                AuditLogUtil.clearRetentionMetadata();
            }
        }
    }
    
    private boolean isSensitiveOperation(String path, String method) {
        // Log POST, PUT, DELETE operations on sensitive paths
        if (!method.equals("GET") && SENSITIVE_PATHS.stream().anyMatch(path::startsWith)) {
            return true;
        }
        // Log all operations on auth and user endpoints
        if (path.startsWith("/api/auth/") || path.startsWith("/api/users")) {
            return true;
        }
        return false;
    }
    
    /**
     * Gets the current username from SecurityContext for consent checking.
     * Returns "anonymous" if not authenticated.
     */
    private String getCurrentUsername(HttpServletRequest request) {
        // Try to get user from security context
        try {
            org.springframework.security.core.Authentication auth = 
                org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof org.springframework.security.core.userdetails.UserDetails) {
                return ((org.springframework.security.core.userdetails.UserDetails) auth.getPrincipal()).getUsername();
            }
        } catch (Exception e) {
            // Ignore
        }
        return "anonymous";
    }
    
    /**
     * Gets the client IP address from the request.
     * 
     * Security: This method prevents IP spoofing by only trusting proxy headers
     * when trusted proxy mode is explicitly enabled. When disabled (default),
     * it always uses request.getRemoteAddr() which cannot be spoofed.
     * 
     * @param request The HTTP servlet request
     * @return The client IP address
     */
    private String getClientIpAddress(HttpServletRequest request) {
        // If trusted proxy is disabled, always use the direct remote address
        // This prevents IP spoofing attacks where malicious clients send fake headers
        if (!trustedProxyEnabled) {
            return request.getRemoteAddr();
        }
        
        // Trusted proxy mode: Check headers but validate and fallback to remote address
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            // X-Forwarded-For can contain multiple IPs (client, proxy1, proxy2, ...)
            // The first IP is the original client IP
            String firstIp = xForwardedFor.split(",")[0].trim();
            if (isValidIpAddress(firstIp)) {
                return firstIp;
            }
            // If invalid IP format, log warning and fallback
            logger.warn("Invalid IP address format in X-Forwarded-For header: {}. Using remote address instead.", firstIp);
        }
        
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty()) {
            if (isValidIpAddress(xRealIp)) {
                return xRealIp;
            }
            // If invalid IP format, log warning and fallback
            logger.warn("Invalid IP address format in X-Real-IP header: {}. Using remote address instead.", xRealIp);
        }
        
        // Fallback to direct remote address if headers are missing or invalid
        return request.getRemoteAddr();
    }
    
    /**
     * Validates if a string is a valid IP address (IPv4 or IPv6).
     * 
     * @param ip The IP address string to validate
     * @return true if valid, false otherwise
     */
    private boolean isValidIpAddress(String ip) {
        if (ip == null || ip.isEmpty()) {
            return false;
        }
        return IP_PATTERN.matcher(ip).matches();
    }
}

