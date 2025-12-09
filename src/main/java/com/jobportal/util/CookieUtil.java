package com.jobportal.util;

import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CookieUtil {

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    private boolean isProduction() {
        if (activeProfile == null || activeProfile.trim().isEmpty()) {
            return false;
        }
        String[] profiles = activeProfile.split(",");
        for (String profile : profiles) {
            String trimmed = profile.trim();
            if (trimmed.equals("prod") || 
                trimmed.equals("production") || 
                trimmed.startsWith("prod-")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Create a secure HttpOnly cookie for access token
     */
    public Cookie createAccessTokenCookie(String token, int maxAgeSeconds) {
        if (token == null) {
            throw new IllegalArgumentException("Token cannot be null");
        }
        if (token.trim().isEmpty()) {
            throw new IllegalArgumentException("Token cannot be empty");
        }
        if (token.length() > 4096) {
            throw new IllegalArgumentException("Token length exceeds maximum cookie size limit of 4096 characters");
        }
        Cookie cookie = new Cookie("access_token", token);
        cookie.setHttpOnly(true);
        cookie.setSecure(isProduction()); // Only send over HTTPS in production
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeSeconds);
        cookie.setAttribute("SameSite", "Strict"); // Prevent CSRF
        return cookie;
    }

    /**
     * Create a secure HttpOnly cookie for refresh token
     */
    public Cookie createRefreshTokenCookie(String token, int maxAgeSeconds) {
        Cookie cookie = new Cookie("refresh_token", token);
        cookie.setHttpOnly(true);
        cookie.setSecure(isProduction()); // Only send over HTTPS in production
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeSeconds);
        cookie.setAttribute("SameSite", "Strict"); // Prevent CSRF
        return cookie;
    }

    /**
     * Create a cookie with maxAge=0 to delete it
     */
    public Cookie deleteCookie(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Cookie name cannot be null");
        }
        if (name.trim().isEmpty()) {
            throw new IllegalArgumentException("Cookie name cannot be empty");
        }
        Cookie cookie = new Cookie(name, "");
        cookie.setHttpOnly(true);
        cookie.setSecure(isProduction());
        cookie.setPath("/");
        cookie.setMaxAge(0);
        cookie.setAttribute("SameSite", "Strict");
        return cookie;
    }
}

