package com.iustin.thewatcher.manipulation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WorldManipulationPolicyTest {
    @Test
    void requiresEnabledFeatureFearThresholdAndSuccessfulRoll() {
        assertTrue(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 34, 35));
        assertFalse(WorldManipulationPolicy.shouldAttempt(false, 100, 55, 0, 100));
        assertFalse(WorldManipulationPolicy.shouldAttempt(true, 54, 55, 0, 100));
        assertFalse(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 35, 35));
    }

    @Test
    void supportsZeroAndOneHundredPercentChanceBoundaries() {
        assertFalse(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 0, 0));
        assertTrue(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 99, 100));
    }

    @Test
    void allowsOnlyUnpoweredOpenStateTogglesOnSupportedBlocks() {
        assertTrue(allowedTransition(false, true, true, false, false));
        assertTrue(allowedTransition(false, true, true, true, false));
    }

    @Test
    void rejectsUnsupportedOrUnsafeBlockTransitions() {
        assertFalse(allowedTransition(true, true, true, false, false));
        assertFalse(allowedTransition(false, false, true, false, false));
        assertFalse(allowedTransition(false, true, false, false, false));
        assertFalse(allowedTransition(false, true, true, false, true));
        assertFalse(allowedTransition(false, true, true, true, true));
        assertFalse(WorldManipulationPolicy.isAllowedTransition(
                false, true, true, false, false, false, false, false));
        assertFalse(WorldManipulationPolicy.isAllowedTransition(
                false, true, true, true, false, false, false, false));
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> WorldManipulationPolicy.shouldAttempt(true, -1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> WorldManipulationPolicy.shouldAttempt(true, 0, 0, 100, 100));
        assertThrows(IllegalArgumentException.class,
                () -> WorldManipulationPolicy.shouldAttempt(true, 0, 0, 0, -1));
    }

    private static boolean allowedTransition(
            boolean originalOpen,
            boolean appliedOpen,
            boolean supportedBlock,
            boolean originalPowered,
            boolean appliedPowered
    ) {
        return WorldManipulationPolicy.isAllowedTransition(
                false,
                true,
                supportedBlock,
                true,
                originalPowered,
                appliedPowered,
                originalOpen,
                appliedOpen
        );
    }
}
