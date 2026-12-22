package com.cafematch.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class GeoTest {

    @Test
    void samePointIsZero() {
        assertThat(Geo.distanceMeters(23.78, 90.41, 23.78, 90.41)).isZero();
    }

    @Test
    void dhakaGulshanToDhanmondiIsAboutSixKm() {
        // Gulshan 1 circle -> Dhanmondi 27
        double d = Geo.distanceMeters(23.7806, 90.4167, 23.7561, 90.3740);
        assertThat(d).isCloseTo(5_120, within(150.0));
    }
}
