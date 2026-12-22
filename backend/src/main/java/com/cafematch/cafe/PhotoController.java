package com.cafematch.cafe;

import java.net.URI;
import java.time.Duration;

import com.cafematch.places.PlacesProvider;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Redirects to a Google-hosted photo URL. The app never sees the Places key.
 * Photo attributions are returned alongside each PhotoRef and must be shown.
 */
@RestController
public class PhotoController {

    private final PlacesProvider places;

    public PhotoController(PlacesProvider places) {
        this.places = places;
    }

    @GetMapping("/api/photos")
    public ResponseEntity<Void> photo(
            @RequestParam @Pattern(regexp = "places/[A-Za-z0-9_-]+/photos/[A-Za-z0-9_-]+") String name,
            @RequestParam(defaultValue = "800") @Min(100) @Max(4800) int maxWidth) {
        String photoUri = places.resolvePhotoUri(name, maxWidth);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(photoUri))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(30)).cachePrivate())
                .build();
    }
}
