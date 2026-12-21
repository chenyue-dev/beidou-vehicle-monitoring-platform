package com.beidoufleet.identity;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {

    public String tenantId() {
        return jwt().getClaimAsString("tenant_id");
    }

    public String username() {
        return jwt().getSubject();
    }

    public String displayName() {
        return jwt().getClaimAsString("display_name");
    }

    private Jwt jwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new IllegalStateException("No authenticated JWT available");
    }
}
