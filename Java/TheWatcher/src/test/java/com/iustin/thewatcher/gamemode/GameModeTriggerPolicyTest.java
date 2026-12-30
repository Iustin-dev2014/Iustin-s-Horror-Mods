package com.iustin.thewatcher.gamemode;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GameModeTriggerPolicyTest {
    @Test
    void fearTriggerRequiresEnabledPolicyAndThreshold() {
        assertTrue(GameModeTriggerPolicy.shouldTrigger(70, 70, true, false, false, 99, 0));
        assertFalse(GameModeTriggerPolicy.shouldTrigger(69, 70, true, false, false, 0, 100));
        assertFalse(GameModeTriggerPolicy.shouldTrigger(100, 70, false, false, false, 99, 0));
    }

    @Test
    void hallucinationTriggerIsIndependentOfFearThreshold() {
        assertTrue(GameModeTriggerPolicy.shouldTrigger(10, 70, false, true, true, 99, 0));
        assertFalse(GameModeTriggerPolicy.shouldTrigger(10, 70, false, true, false, 99, 0));
    }

    @Test
    void randomTriggerRequiresFearThresholdAndRollBelowChance() {
        assertTrue(GameModeTriggerPolicy.shouldTrigger(80, 70, false, false, false, 2, 3));
        assertFalse(GameModeTriggerPolicy.shouldTrigger(80, 70, false, false, false, 3, 3));
        assertFalse(GameModeTriggerPolicy.shouldTrigger(69, 70, false, false, false, 0, 100));
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> GameModeTriggerPolicy.shouldTrigger(-1, 0, true, false, false, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> GameModeTriggerPolicy.shouldTrigger(0, 0, true, false, false, 100, 0));
        assertThrows(IllegalArgumentException.class,
                () -> GameModeTriggerPolicy.shouldTrigger(0, 0, true, false, false, 0, 101));
    }
}
