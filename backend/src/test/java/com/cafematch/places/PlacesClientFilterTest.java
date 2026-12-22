package com.cafematch.places;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.cafematch.places.GooglePlace.LatLng;
import com.cafematch.places.GooglePlace.LocalizedText;
import org.junit.jupiter.api.Test;

class PlacesClientFilterTest {

    @Test
    void closedAndInternetCafesAreNeverCandidates() {
        assertThat(PlacesClient.usable(place("Brew Lab", "OPERATIONAL"))).isTrue();
        assertThat(PlacesClient.usable(place("Brew Lab", null))).isTrue(); // status not requested
        assertThat(PlacesClient.usable(place("Brew Lab", "CLOSED_TEMPORARILY"))).isFalse();
        assertThat(PlacesClient.usable(place("Brew Lab", "CLOSED_PERMANENTLY"))).isFalse();
        assertThat(PlacesClient.usable(place("M.A COMPUTER", "OPERATIONAL"))).isFalse();
    }

    @Test
    void mergeKeepsTheFirstOfEachPlace() {
        GooglePlace a = place("A", null);
        GooglePlace b = new GooglePlace("id-b", new LocalizedText("B", "en"), null, null, new LatLng(0, 0), null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                List.of());
        assertThat(PlacesClient.merge(List.of(List.of(a, b), List.of(b, a)))).containsExactly(a, b);
    }

    private static GooglePlace place(String name, String status) {
        return new GooglePlace("id-" + name, new LocalizedText(name, "en"), null, null, new LatLng(0, 0), null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                List.of(), "cafe", status);
    }
}
