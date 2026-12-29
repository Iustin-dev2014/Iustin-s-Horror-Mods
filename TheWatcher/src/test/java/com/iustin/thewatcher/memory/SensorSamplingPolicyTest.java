package com.iustin.thewatcher.memory;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SensorSamplingPolicyTest {
    @Test
    void samplesOnlyAtConfiguredTickIntervals() {
        assertTrue(SensorSamplingPolicy.shouldSample(200, 200));
        assertTrue(SensorSamplingPolicy.shouldSample(1200, 200));
        assertFalse(SensorSamplingPolicy.shouldSample(201, 200));
    }

    @Test
    void detectsCrouchedStationaryHidingButNotMovementOrStanding() {
        assertTrue(SensorSamplingPolicy.shouldRecordHiding(true, 0.0D));
        assertTrue(SensorSamplingPolicy.shouldRecordHiding(true, 0.0025D));
        assertFalse(SensorSamplingPolicy.shouldRecordHiding(false, 0.0D));
        assertFalse(SensorSamplingPolicy.shouldRecordHiding(true, 0.01D));
    }

    @Test
    void rejectsInvalidSamplingInputs() {
        assertThrows(IllegalArgumentException.class, () -> SensorSamplingPolicy.shouldSample(-1, 20));
        assertThrows(IllegalArgumentException.class, () -> SensorSamplingPolicy.shouldSample(20, 0));
        assertThrows(IllegalArgumentException.class, () -> SensorSamplingPolicy.shouldRecordHiding(true, Double.NaN));
    }
}
