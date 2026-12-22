package com.cafematch.owner;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Admins (who approve café claims) are listed by email in ADMIN_EMAILS, comma-separated. */
@Component
public class AdminPolicy {

    private final Set<String> emails;

    public AdminPolicy(@Value("${cafematch.admin-emails:}") String emails) {
        this.emails = Arrays.stream(emails.split(","))
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isAdmin(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        // Supabase only issues tokens for confirmed emails when confirmation is on; never trust an unconfirmed one.
        return email != null && emails.contains(email.toLowerCase(Locale.ROOT));
    }

    public void requireAdmin(Jwt jwt) {
        if (!isAdmin(jwt)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only CafeMatch admins can do this.");
    }
}
