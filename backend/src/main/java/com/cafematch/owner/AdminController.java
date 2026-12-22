package com.cafematch.owner;

import java.util.List;
import java.util.UUID;

import com.cafematch.owner.OwnerRepository.ReviewItem;
import com.cafematch.owner.OwnerRepository.Status;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Admin review of café claims: a real café's facts are only editable after a person has checked the claim. */
@RestController
@RequestMapping("/api/admin/claims")
public class AdminController {

    private final OwnerRepository owners;
    private final AdminPolicy admins;

    public AdminController(OwnerRepository owners, AdminPolicy admins) {
        this.owners = owners;
        this.admins = admins;
    }

    @GetMapping
    public List<ReviewItem> list(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "PENDING") Status status) {
        admins.requireAdmin(jwt);
        return owners.claimsForReview(status);
    }

    @PostMapping("/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        decide(jwt, id, true);
    }

    @PostMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        decide(jwt, id, false);
    }

    private void decide(Jwt jwt, UUID id, boolean approve) {
        admins.requireAdmin(jwt);
        if (!owners.decide(id, approve)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That claim was already decided or doesn't exist.");
        }
    }
}
