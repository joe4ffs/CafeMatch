package com.cafematch.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.cafematch.ai.PreferenceParser.RawPreferences;
import com.cafematch.recommendation.Preferences;
import com.cafematch.recommendation.Preferences.Mood;
import com.cafematch.recommendation.Preferences.Purpose;
import com.cafematch.recommendation.Preferences.Requirement;
import com.cafematch.recommendation.Preferences.Vibe;
import com.cafematch.recommendation.RecommendationDtos.ParseResponse;
import org.junit.jupiter.api.Test;

class PreferenceParserTest {

    @Test
    void mapsValidOutput() {
        Preferences p = new RawPreferences("tired", List.of("QUIET", "cozy"), "STUDY", 500.0, 2.0,
                List.of("WIFI"), List.of("POWER_OUTLETS"), null, " Gulshan 2 ", "area", null, "Quiet place to study").toPreferences();

        assertThat(p.mood()).isEqualTo(Mood.TIRED);
        assertThat(p.vibes()).containsExactlyInAnyOrder(Vibe.QUIET, Vibe.COZY);
        assertThat(p.purpose()).isEqualTo(Purpose.STUDY);
        assertThat(p.budgetMax()).isEqualTo(500);
        assertThat(p.maxDistanceKm()).isEqualTo(2.0);
        assertThat(p.requirements()).containsExactly(Requirement.WIFI);
        assertThat(p.niceToHave()).containsExactly(Requirement.POWER_OUTLETS);
        assertThat(p.openNow()).isNull();
        assertThat(p.place()).isEqualTo("Gulshan 2");
        assertThat(p.placeKind()).isEqualTo(Preferences.PlaceKind.AREA);
    }

    @Test
    void dropsUnknownValuesAndClampsNumbers() {
        Preferences p = new RawPreferences("hangry", List.of("QUIET", "SPOOKY"), "DANCE", 1e9, 500.0,
                List.of("PARKING"), List.of("JACUZZI"), true, "null", "CAFE", true, "x").toPreferences();

        assertThat(p.mood()).isNull();
        assertThat(p.vibes()).containsExactly(Vibe.QUIET);
        assertThat(p.purpose()).isNull();
        assertThat(p.budgetMax()).isEqualTo(100_000);
        assertThat(p.maxDistanceKm()).isEqualTo(20.0);
        assertThat(p.requirements()).isEmpty();
        assertThat(p.niceToHave()).isEmpty();
        assertThat(p.openNow()).isNull(); // only an explicit "later" (false) is kept
        assertThat(p.place()).isNull(); // the model wrote the word "null"
        assertThat(p.placeKind()).isNull(); // no place, so no kind
    }

    @Test
    void treatsNonPositiveNumbersAsUnset() {
        Preferences p = new RawPreferences(null, null, null, 0.0, -1.0, null, null, false, null, null, null, "x").toPreferences();
        assertThat(p.budgetMax()).isNull();
        assertThat(p.maxDistanceKm()).isNull();
        assertThat(p.openNow()).isFalse();
    }

    @Test
    void basicReaderKeepsTheAreaAndBudgetWhenTheAiIsUnavailable() {
        ParseResponse r = PreferenceParser.parseBasic("mirpur 10 e 300 taka r moddhe adda").orElseThrow();
        assertThat(r.preferences().place()).isEqualTo("Mirpur 10");
        assertThat(r.preferences().placeKind()).isEqualTo(Preferences.PlaceKind.AREA);
        assertThat(r.preferences().budgetMax()).isEqualTo(300);
        assertThat(r.summary()).isEqualTo("Looking for a café in Mirpur 10, up to ৳300.");

        assertThat(PreferenceParser.parseBasic("ধানমন্ডি ২৭ এ ৫০০ টাকার মধ্যে").orElseThrow().preferences())
                .satisfies(p -> {
                    assertThat(p.place()).isEqualTo("Dhanmondi 27");
                    assertThat(p.budgetMax()).isEqualTo(500); // "৫০০ টাকার" = "within 500 taka"
                });
        assertThat(PreferenceParser.parseBasic("quiet place to study")).isEmpty();
    }

    @Test
    void recognisesAskingForTheFamousOnes() {
        assertThat(PreferenceParser.asksForPopular("most famous cafe in gulshan")).isTrue();
        assertThat(PreferenceParser.asksForPopular("banani r best coffee shop")).isTrue();
        assertThat(PreferenceParser.asksForPopular("sobcheye jonopriyo cafe")).isTrue();
        assertThat(PreferenceParser.asksForPopular("গুলশানের সেরা ক্যাফে")).isTrue();
        assertThat(PreferenceParser.asksForPopular("quiet cafe to study")).isFalse();
        assertThat(PreferenceParser.parseBasic("most famous cafe in gulshan").orElseThrow().preferences().wantsPopular())
                .isTrue();
    }
}
