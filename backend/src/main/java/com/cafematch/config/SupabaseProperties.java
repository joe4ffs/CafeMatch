package com.cafematch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cafematch.supabase")
public record SupabaseProperties(String url, String jwtSecret) {

    public boolean hasUrl() {
        return url != null && !url.isBlank();
    }

    public boolean hasJwtSecret() {
        return jwtSecret != null && !jwtSecret.isBlank();
    }

    /** Supabase Auth's token issuer, e.g. https://abcd.supabase.co/auth/v1 */
    public String issuer() {
        return url.replaceAll("/+$", "") + "/auth/v1";
    }
}
