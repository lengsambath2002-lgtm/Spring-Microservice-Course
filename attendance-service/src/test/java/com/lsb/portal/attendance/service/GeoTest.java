package com.lsb.portal.attendance.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoTest {

    @Test
    void samePoint_isZero() {
        assertThat(Geo.distanceMeters(11.5564, 104.9282, 11.5564, 104.9282)).isZero();
    }

    @Test
    void oneThousandthOfADegreeOfLatitude_isAbout111Metres() {
        assertThat(Geo.distanceMeters(11.5564, 104.9282, 11.5574, 104.9282)).isCloseTo(111.2, within(0.5));
    }

    @Test
    void phnomPenhToSiemReap_isAbout230Km() {
        assertThat(Geo.distanceMeters(11.5564, 104.9282, 13.3633, 103.8564) / 1000).isCloseTo(230, within(5.0));
    }
}
