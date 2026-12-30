package com.iustin.thewatcher.fear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FearProgressionPolicyTest {
    @Test
    void combinesProximitySightAndHuntPressure() {
        assertEquals(4, FearProgressionPolicy.nearbyGain(1, 1, 2, true, true));
        assertEquals(1, FearProgressionPolicy.nearbyGain(1, 1, 2, false, false));
    }

    @Test
    void decayNeverDropsBelowZeroOrExceedsMaximum() {
        assertEquals(0, FearProgressionPolicy.safeDecay(0, 100));
        assertEquals(99, FearProgressionPolicy.safeDecay(100, 100));
        assertEquals(0, FearProgressionPolicy.safeDecay(-10, 100));
    }

    @Test
    void rejectsNegativeProgressionInputs() {
        assertThrows(
                IllegalArgumentException.class,
                () -> FearProgressionPolicy.nearbyGain(1, -1, 0, false, false)
        );
    }
}
