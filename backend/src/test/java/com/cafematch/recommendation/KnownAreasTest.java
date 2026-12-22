package com.cafematch.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class KnownAreasTest {

    @Test
    void findsTheAreaAndWhatFollowsIt() {
        assertThat(KnownAreas.find("mirpur 10 e adda dibo")).hasValue("Mirpur 10");
        assertThat(KnownAreas.find("uttara sector 7 te quiet cafe")).hasValue("Uttara Sector 7");
        assertThat(KnownAreas.find("Bashundhara R/A coffee")).hasValue("Bashundhara R/A");
        assertThat(KnownAreas.find("cafe near Baily Road")).hasValue("Bailey Road");
        assertThat(KnownAreas.find("old dhaka te cha khabo")).hasValue("Old Dhaka");
        assertThat(KnownAreas.find("moghbazar coffee")).hasValue("Moghbazar");
    }

    @Test
    void readsBanglaNamesAndDigits() {
        assertThat(KnownAreas.find("ধানমন্ডি ২৭ এ ক্যাফে")).hasValue("Dhanmondi 27");
        assertThat(KnownAreas.find("পুরান ঢাকায় চা")).hasValue("Old Dhaka"); // inflected forms still match
        assertThat(KnownAreas.find("পুরান ঢাকা তে চা")).hasValue("Old Dhaka");
    }

    @Test
    void ignoresTextWithoutAnAreaAndDhakaAlone() {
        assertThat(KnownAreas.find("quiet cafe to study under 500 taka")).isEmpty();
        assertThat(KnownAreas.find("best cafe in dhaka")).isEmpty();
        assertThat(KnownAreas.find("north end coffee")).isEmpty();
    }

    @Test
    void tellsAreasFromCafes() {
        assertThat(KnownAreas.isArea("Gulshan 2")).isTrue();
        assertThat(KnownAreas.isArea("Dhanmondi 27")).isTrue();
        assertThat(KnownAreas.isArea("North End Coffee Roasters")).isFalse();
        assertThat(KnownAreas.isArea("Biancaffé Gulshan")).isFalse();
    }
}
