package com.cafematch.owner;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

    public record Me(String email, boolean admin) {}

    private final AdminPolicy admins;

    public AccountController(AdminPolicy admins) {
        this.admins = admins;
    }

    @GetMapping("/api/me")
    public Me me(@AuthenticationPrincipal Jwt jwt) {
        return new Me(jwt.getClaimAsString("email"), admins.isAdmin(jwt));
    }
}
