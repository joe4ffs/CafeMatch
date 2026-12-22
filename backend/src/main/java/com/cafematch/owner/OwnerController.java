package com.cafematch.owner;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.cafematch.intelligence.Attribute;
import com.cafematch.owner.OwnerRepository.Claim;
import com.cafematch.owner.OwnerRepository.Role;
import com.cafematch.owner.OwnerRepository.Status;
import com.cafematch.places.GooglePlace;
import com.cafematch.places.PlacesProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Café owners: claim a café, then confirm its facts. Confirmed facts outweigh every other evidence source. */
@RestController
@RequestMapping("/api/owner")
public class OwnerController {

    static final String PLACE_ID = "[A-Za-z0-9_-]{10,300}";

    public record ClaimRequest(
            @NotNull @Pattern(regexp = PLACE_ID) String placeId,
            @NotNull Role role,
            @Size(max = 40) @Pattern(regexp = "[0-9+()\\- ]*", message = "may only contain digits, spaces and + ( ) -") String phone,
            @Size(max = 1000) String note) {}

    /** A null value means "not sure": nothing is claimed about that attribute. */
    public record FactsRequest(@NotNull Map<Attribute, Boolean> facts) {}

    public record CafeFacts(String placeId, String cafeName, Map<Attribute, Boolean> facts) {}

    private final OwnerRepository owners;
    private final PlacesProvider places;

    public OwnerController(OwnerRepository owners, PlacesProvider places) {
        this.owners = owners;
        this.places = places;
    }

    @PostMapping("/claims")
    public Claim claim(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ClaimRequest request) {
        GooglePlace place = places.getPlace(request.placeId());
        String name = place.displayName() == null ? "Unnamed café" : place.displayName().text();
        // Demo cafés are fictional, so anyone may try the owner tools on them; real cafés wait for an admin.
        Status initial = request.placeId().startsWith("demo_") ? Status.APPROVED : Status.PENDING;
        return owners.upsertClaim(userId(jwt), request.placeId(), name, request.role(), blankToNull(request.phone()),
                blankToNull(request.note()), initial);
    }

    @GetMapping("/claims")
    public List<Claim> claims(@AuthenticationPrincipal Jwt jwt) {
        return owners.claims(userId(jwt));
    }

    @GetMapping("/cafes/{placeId}/facts")
    public CafeFacts facts(@AuthenticationPrincipal Jwt jwt, @PathVariable @Pattern(regexp = PLACE_ID) String placeId) {
        Claim claim = requireApproved(jwt, placeId);
        return new CafeFacts(placeId, claim.cafeName(), owners.ownerFacts(placeId));
    }

    @PutMapping("/cafes/{placeId}/facts")
    public CafeFacts saveFacts(@AuthenticationPrincipal Jwt jwt, @PathVariable @Pattern(regexp = PLACE_ID) String placeId,
            @Valid @RequestBody FactsRequest request) {
        Claim claim = requireApproved(jwt, placeId);
        Map<Attribute, Boolean> known = new EnumMap<>(Attribute.class);
        request.facts().forEach((attribute, value) -> {
            if (attribute != null && value != null) known.put(attribute, value);
        });
        owners.replaceOwnerFacts(userId(jwt), placeId, known);
        return new CafeFacts(placeId, claim.cafeName(), owners.ownerFacts(placeId));
    }

    private Claim requireApproved(Jwt jwt, String placeId) {
        Claim claim = owners.findClaim(userId(jwt), placeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "You haven't claimed this café."));
        if (claim.status() != Status.APPROVED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, claim.status() == Status.PENDING
                    ? "Your claim for this café is still being reviewed."
                    : "Your claim for this café was not approved.");
        }
        return claim;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
