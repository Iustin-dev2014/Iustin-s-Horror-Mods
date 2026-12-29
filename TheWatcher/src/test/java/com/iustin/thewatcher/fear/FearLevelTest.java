package com.iustin.thewatcher.fear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FearLevelTest {
    @Test
    void clampsValuesToTheSupportedRange() {
        assertEquals(0, new FearLevel(-10).value());
        assertEquals(100, new FearLevel(150).value());
    }

    @Test
    void increaseAndDecreaseAreBounded() {
        FearLevel fear = new FearLevel(95).increase(20).decrease(200);
        assertEquals(0, fear.value());
    }

    @Test
    void rejectsNegativeDeltas() {
        FearLevel fear = new FearLevel(50);
        assertThrows(IllegalArgumentException.class, () -> fear.increase(-1));
        assertThrows(IllegalArgumentException.class, () -> fear.decrease(-1));
    }

    @Test
    void exposesNormalizedValue() {
        assertEquals(0.5D, new FearLevel(50).normalized());
    }
}
