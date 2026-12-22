package com.cafematch.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import com.cafematch.places.PlacesProvider;
import com.cafematch.places.PlacesProvider.LocationSuggestion;
import org.junit.jupiter.api.Test;

class LocationServiceTest {

    private final AtomicLong now = new AtomicLong(0);
    private final PlacesProvider places = mock(PlacesProvider.class);
    private final LocationService service = new LocationService(places, new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
    });

    @Test
    void repeatsNearbyAreServedFromCacheUntilTheyExpire() {
        when(places.suggestLocations(anyString(), any(), any(), any()))
                .thenReturn(List.of(new LocationSuggestion("id1", "Dhanmondi", "Dhaka")));

        service.suggest("Dhan", 23.7461, 90.3742, "session-one");
        service.suggest("  dhan ", 23.7470, 90.3738, "session-two");
        verify(places, times(1)).suggestLocations(anyString(), any(), any(), any());

        service.suggest("dhan", 22.35, 91.78, "session-three");
        verify(places, times(2)).suggestLocations(anyString(), any(), any(), any());

        now.addAndGet(LocationService.TTL_MS);
        service.suggest("dhan", 23.7461, 90.3742, "session-four");
        verify(places, times(3)).suggestLocations(anyString(), any(), any(), any());
    }

    @Test
    void sendsTheTrimmedQuery() {
        when(places.suggestLocations(anyString(), any(), any(), any())).thenReturn(List.of());
        service.suggest("  green   road ", null, null, null);
        verify(places).suggestLocations("green road", null, null, null);
        assertThat(service.suggest("green road", null, null, null)).isEmpty();
    }
}
