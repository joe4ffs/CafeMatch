package com.cafematch.favorite;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.cafematch.cafe.CafeDtos.CafeSummary;
import com.cafematch.cafe.CafeService;
import com.cafematch.places.PlaceNotFoundException;
import com.cafematch.places.PlacesProvider;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {

    private static final int MAX_FAVORITES = 50;
    private static final String PLACE_ID = "[A-Za-z0-9_-]{10,300}";

    /** {@code cafe} is null when the place can no longer be loaded (e.g. it closed down). */
    public record FavoriteCafe(String placeId, OffsetDateTime savedAt, CafeSummary cafe) {}

    private final FavoriteRepository favorites;
    private final PlacesProvider places;

    public FavoriteController(FavoriteRepository favorites, PlacesProvider places) {
        this.favorites = favorites;
        this.places = places;
    }

    /** Just the ids: cheap, used to draw the heart state on every card. */
    @GetMapping("/ids")
    public List<String> ids(@AuthenticationPrincipal Jwt jwt) {
        return favorites.findAll(userId(jwt), MAX_FAVORITES).stream().map(FavoriteRepository.Favorite::placeId).toList();
    }

    /** Saved cafés with fresh data from the places provider (Places content is never stored). */
    @GetMapping
    public List<FavoriteCafe> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DecimalMin("-90") @DecimalMax("90") Double lat,
            @RequestParam(required = false) @DecimalMin("-180") @DecimalMax("180") Double lng) {
        return favorites.findAll(userId(jwt), MAX_FAVORITES).stream()
                .map(f -> new FavoriteCafe(f.placeId(), f.savedAt(), load(f.placeId(), lat, lng)))
                .toList();
    }

    @PutMapping("/{placeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@AuthenticationPrincipal Jwt jwt, @PathVariable @Pattern(regexp = PLACE_ID) String placeId) {
        favorites.add(userId(jwt), placeId);
    }

    @DeleteMapping("/{placeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable @Pattern(regexp = PLACE_ID) String placeId) {
        favorites.remove(userId(jwt), placeId);
    }

    private CafeSummary load(String placeId, Double lat, Double lng) {
        try {
            return CafeService.toSummary(places.getPlace(placeId), lat, lng);
        } catch (PlaceNotFoundException e) {
            return null;
        }
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
