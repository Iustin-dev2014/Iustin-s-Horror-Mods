package com.iustin.thewatcher.ritual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RitualProgressPolicyTest {
    @Test
    void interruptionRemovesConfiguredPercentage() {
        assertEquals(450, RitualProgressPolicy.afterInterruption(600, 600, 25));
    }

    @Test
    void interruptionNeverMakesProgressNegative() {
        assertEquals(0, RitualProgressPolicy.afterInterruption(20, 600, 25));
    }

    @Test
    void fullPenaltyResetsProgress() {
        assertEquals(0, RitualProgressPolicy.afterInterruption(600, 600, 100));
    }

    @Test
    void rejectsInvalidPenalty() {
        assertThrows(
                IllegalArgumentException.class,
                () -> RitualProgressPolicy.afterInterruption(100, 600, 101)
        );
    }
}
