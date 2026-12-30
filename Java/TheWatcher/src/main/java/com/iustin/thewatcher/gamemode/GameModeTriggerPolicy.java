package com.iustin.thewatcher.gamemode;

/** Pure trigger policy for temporary, server-owned GameMode events. */
public final class GameModeTriggerPolicy {
    private GameModeTriggerPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean shouldTrigger(
            int fear,
            int minimumFear,
            boolean fearTriggerEnabled,
            boolean hallucinationTriggered,
            boolean hallucinationTriggerEnabled,
            int randomRoll,
            int randomChancePercent
    ) {
        if (fear < 0 || minimumFear < 0 || randomRoll < 0 || randomRoll > 99
                || randomChancePercent < 0 || randomChancePercent > 100) {
            throw new IllegalArgumentException("GameMode trigger inputs are outside their valid ranges.");
        }
        if (hallucinationTriggerEnabled && hallucinationTriggered) {
            return true;
        }
        if (fear < minimumFear) {
            return false;
        }
        return fearTriggerEnabled || randomRoll < randomChancePercent;
    }
}
