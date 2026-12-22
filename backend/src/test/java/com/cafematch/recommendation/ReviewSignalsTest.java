package com.cafematch.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.cafematch.recommendation.ReviewSignals.Evidence;
import com.cafematch.recommendation.ReviewSignals.Signal;
import org.junit.jupiter.api.Test;

class ReviewSignalsTest {

    @Test
    void countsPositiveAndNegativeMentionsPerReview() {
        Map<Signal, Evidence> ev = ReviewSignals.analyze(List.of(
                "Very quiet and peaceful, perfect to study with my laptop. Free WiFi!",
                "Nice and calm in the morning.",
                "Way too loud on weekends."));

        assertThat(ev.get(Signal.QUIET)).isEqualTo(new Evidence(2, 1, 3));
        assertThat(ev.get(Signal.WORK_FRIENDLY)).isEqualTo(new Evidence(1, 0, 3));
        assertThat(ev.get(Signal.WIFI)).isEqualTo(new Evidence(1, 0, 3));
        assertThat(ev.get(Signal.ROMANTIC).isKnown()).isFalse();
    }

    @Test
    void handlesNegation() {
        Map<Signal, Evidence> ev = ReviewSignals.analyze(List.of(
                "It is not quiet at all.",
                "There is no wifi here.",
                "Never crowded, lovely spot."));

        assertThat(ev.get(Signal.QUIET)).isEqualTo(new Evidence(1, 1, 3)); // "not quiet" vs "never crowded"
        assertThat(ev.get(Signal.WIFI)).isEqualTo(new Evidence(0, 1, 3));
    }

    @Test
    void matchesWholeWordsOnly() {
        Map<Signal, Evidence> ev = ReviewSignals.analyze(List.of("Great for students, calmly served."));
        assertThat(ev.get(Signal.WORK_FRIENDLY).isKnown()).isFalse(); // "students" is not "study"
        assertThat(ev.get(Signal.QUIET).isKnown()).isFalse();         // "calmly" is not "calm"
    }

    @Test
    void scoreShrinksTowardNeutralWithFewMentions() {
        assertThat(new Evidence(1, 0, 5).score()).isEqualTo(0.75);
        assertThat(new Evidence(4, 0, 5).score()).isEqualTo(1.0);
        assertThat(new Evidence(0, 0, 5).score()).isNull();
    }
}
