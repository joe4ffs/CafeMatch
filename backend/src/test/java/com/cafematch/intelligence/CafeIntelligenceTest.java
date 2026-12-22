package com.cafematch.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.cafematch.intelligence.Observation.Source;
import org.junit.jupiter.api.Test;

class CafeIntelligenceTest {

    @Test
    void unknownAttributesStayUnknown() {
        CafeIntelligence intel = CafeIntelligence.aggregate(List.of(), 0);

        AttributeEstimate wifi = intel.get(Attribute.WIFI);
        assertThat(wifi.isKnown()).isFalse();
        assertThat(wifi.value()).isNull();
        assertThat(wifi.score()).isNull();
        assertThat(wifi.scoreOrNeutral()).isEqualTo(0.5);
    }

    @Test
    void googleListingIsHighConfidenceOnItsOwn() {
        CafeIntelligence intel = CafeIntelligence.aggregate(
                List.of(new Observation(Attribute.OUTDOOR_SEATING, true, Source.GOOGLE_LISTING)), 3);

        AttributeEstimate outdoor = intel.get(Attribute.OUTDOOR_SEATING);
        assertThat(outdoor.value()).isTrue();
        assertThat(outdoor.confidence()).isEqualTo(Confidence.HIGH);
        assertThat(outdoor.basis()).isEqualTo("Google Maps listing");
    }

    @Test
    void reviewMentionsBuildConfidenceGradually() {
        Observation quiet = new Observation(Attribute.QUIETNESS, true, Source.REVIEW);

        assertThat(CafeIntelligence.aggregate(List.of(quiet), 5).get(Attribute.QUIETNESS).confidence()).isEqualTo(Confidence.LOW);
        assertThat(CafeIntelligence.aggregate(List.of(quiet, quiet), 5).get(Attribute.QUIETNESS).confidence()).isEqualTo(Confidence.MEDIUM);

        AttributeEstimate three = CafeIntelligence.aggregate(List.of(quiet, quiet, quiet), 5).get(Attribute.QUIETNESS);
        assertThat(three.confidence()).isEqualTo(Confidence.HIGH);
        assertThat(three.score()).isEqualTo(1.0);
        assertThat(three.basis()).isEqualTo("3 of 5 recent reviews");
    }

    @Test
    void conflictingEvidenceLandsInTheMiddle() {
        AttributeEstimate mixed = CafeIntelligence.aggregate(List.of(
                new Observation(Attribute.QUIETNESS, true, Source.REVIEW),
                new Observation(Attribute.QUIETNESS, false, Source.REVIEW)), 4).get(Attribute.QUIETNESS);

        assertThat(mixed.score()).isEqualTo(0.5);
        assertThat(mixed.confidence()).isEqualTo(Confidence.MEDIUM);
    }

    @Test
    void ownerConfirmationOutweighsASingleComplaint() {
        AttributeEstimate wifi = CafeIntelligence.aggregate(List.of(
                new Observation(Attribute.WIFI, true, Source.CAFE_OWNER),
                new Observation(Attribute.WIFI, false, Source.REVIEW)), 3).get(Attribute.WIFI);

        assertThat(wifi.value()).isTrue();
        assertThat(wifi.basis()).isEqualTo("Confirmed by the café · 1 of 3 recent reviews");
    }
}
