package com.coworkhub.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

/** Helpers to read the authenticated user (role and member id) from the JWT. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static boolean hasRole(Authentication authentication, String role) {
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (authority.getAuthority().equals("ROLE_" + role)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isStaff(Authentication authentication) {
        return hasRole(authentication, "ADMIN") || hasRole(authentication, "RECEPTIONIST");
    }

    public static Optional<Long> memberId(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken token) {
            Object claim = token.getToken().getClaim("memberId");
            if (claim instanceof Number number) {
                return Optional.of(number.longValue());
            }
        }
        return Optional.empty();
    }

    public static String username(Authentication authentication) {
        return authentication == null ? null : authentication.getName();
    }
}
