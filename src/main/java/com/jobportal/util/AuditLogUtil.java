package com.jobportal.util;

import com.jobportal.model.User;
import com.jobportal.repository.UserRepository;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Utility class for audit logging operations with privacy protection.
 * Handles pseudonymization, consent checking, and retention metadata.
 */
public class AuditLogUtil {

    /**
     * Extracts user ID from SecurityContext.
     * Returns null if user is not authenticated or user not found.
     * 
     * @param userRepository Repository to lookup user by username
     * @return User ID (Long) or null if not found/authenticated
     */
    public static Long getUserIdFromSecurityContext(UserRepository userRepository) {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserDetails) {
                String username = ((UserDetails) auth.getPrincipal()).getUsername();
                User user = userRepository.findByUsername(username);
                return user != null ? user.getId() : null;
            }
        } catch (Exception e) {
            // Ignore exceptions - return null for anonymous/unauthenticated users
        }
        return null;
    }

    /**
     * Checks if audit logging is enabled both globally (via config) and per-user (via consent field).
     * 
     * @param username Username to check consent for
     * @param userRepository Repository to lookup user
     * @param globalAuditLoggingEnabled Global configuration toggle
     * @return true if both global toggle is enabled AND user has given consent
     */
    public static boolean hasAuditLoggingConsent(String username, UserRepository userRepository, 
                                                 boolean globalAuditLoggingEnabled) {
        // If global toggle is disabled, no logging regardless of user consent
        if (!globalAuditLoggingEnabled) {
            return false;
        }
        
        // If username is null or "anonymous", allow logging (no PII concern)
        if (username == null || "anonymous".equals(username)) {
            return true;
        }
        
        try {
            User user = userRepository.findByUsername(username);
            if (user == null) {
                // User not found - allow logging for anonymous/unauthenticated requests
                return true;
            }
            
            // Check user consent field - null/false means no consent
            Boolean consent = user.getAuditLoggingConsent();
            return consent != null && consent;
        } catch (Exception e) {
            // On error, default to no consent (fail-safe)
            return false;
        }
    }

    /**
     * Sets MDC (Mapped Diagnostic Context) with retention metadata for audit logs.
     * This metadata can be used by log aggregation systems for retention policies and access controls.
     * 
     * @param retentionDays Number of days logs should be retained
     */
    public static void setRetentionMetadata(int retentionDays) {
        MDC.put("retentionDays", String.valueOf(retentionDays));
        MDC.put("logType", "audit");
        MDC.put("accessLevel", "restricted");
    }

    /**
     * Clears all MDC context values.
     * Should be called after logging is complete to avoid context leakage.
     */
    public static void clearRetentionMetadata() {
        MDC.remove("retentionDays");
        MDC.remove("logType");
        MDC.remove("accessLevel");
        // Clear all MDC to ensure no context leakage
        MDC.clear();
    }
}






