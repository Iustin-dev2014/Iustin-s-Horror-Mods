package com.iustin.thewatcher.encounter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AdaptiveEncounterSchedulerTest {
    @Test
    void reducesIntervalForHighFearAndIncreasesItForLowPressure() {
        assertEquals(600, AdaptiveEncounterScheduler.intervalTicks(1200, 3, 80, 100));
        assertEquals(2400, AdaptiveEncounterScheduler.intervalTicks(1200, 3, 10, 100));
        assertEquals(1200, AdaptiveEncounterScheduler.intervalTicks(1200, 3, 50, 100));
        assertEquals(4800, AdaptiveEncounterScheduler.intervalTicks(1200, 0, 0, 100));
    }

    @Test
    void clampsIntervalsAndRejectsInvalidInputs() {
        assertEquals(120000, AdaptiveEncounterScheduler.intervalTicks(120000, 0, 0, 100));
        assertEquals(20, AdaptiveEncounterScheduler.intervalTicks(20, 1, 100, 100));
        assertThrows(
                IllegalArgumentException.class,
                () -> AdaptiveEncounterScheduler.intervalTicks(0, 1, 0, 100)
        );
    }
}
