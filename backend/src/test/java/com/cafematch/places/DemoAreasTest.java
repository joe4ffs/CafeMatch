package com.cafematch.places;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DemoAreasTest {

    @Test
    void suggestsPrefixMatchesFirstThenWordMatches() {
        assertThat(DemoAreas.suggest("ba", 6)).extracting(PlacesProvider.LocationSuggestion::name)
                .startsWith("Badda", "Banani", "Baridhara", "Bashundhara City", "Bashundhara R/A");
        assertThat(DemoAreas.suggest("city", 6)).extracting(PlacesProvider.LocationSuggestion::name)
                .containsExactly("Bashundhara City");
        assertThat(DemoAreas.suggest("DHAN", 6)).extracting(PlacesProvider.LocationSuggestion::name)
                .containsExactly("Dhanmondi");
    }

    @Test
    void unknownInputSuggestsNothingAndUnknownIdIsNotResolved() {
        assertThat(DemoAreas.suggest("zzz", 6)).isEmpty();
        assertThat(DemoAreas.suggest("   ", 6)).isEmpty();
        assertThat(DemoAreas.resolve("demo-area-atlantis")).isEmpty();
    }

    @Test
    void suggestionIdsResolveToTheirArea() {
        var pick = DemoAreas.suggest("gulshan", 1).getFirst();
        var resolved = DemoAreas.resolve(pick.id()).orElseThrow();
        assertThat(resolved.name()).isEqualTo("Gulshan");
        assertThat(resolved.lat()).isBetween(23.7, 23.9);
        assertThat(pick.id()).matches("[A-Za-z0-9_-]{3,300}");
    }
}
