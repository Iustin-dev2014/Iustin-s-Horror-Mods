package com.iustin.thewatcher.manipulation;

/** Pure policy for bounded world-manipulation attempts. */
public final class WorldManipulationPolicy {
    private WorldManipulationPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean shouldAttempt(
            boolean enabled,
            int fear,
            int minimumFear,
            int randomRoll,
            int chancePercent
    ) {
        if (fear < 0 || minimumFear < 0 || randomRoll < 0 || randomRoll > 99
                || chancePercent < 0 || chancePercent > 100) {
            throw new IllegalArgumentException("World manipulation inputs are outside their valid ranges.");
        }
        return enabled && fear >= minimumFear && randomRoll < chancePercent;
    }
}
