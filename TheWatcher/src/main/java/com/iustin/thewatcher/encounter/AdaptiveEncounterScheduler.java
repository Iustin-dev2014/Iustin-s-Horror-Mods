package com.iustin.thewatcher.encounter;

/** Computes bounded encounter evaluation intervals from the current encounter pressure. */
public final class AdaptiveEncounterScheduler {
    private static final int MIN_INTERVAL_TICKS = 20;
    private static final int MAX_INTERVAL_TICKS = 120000;

    private AdaptiveEncounterScheduler() {
        throw new IllegalStateException("Utility class");
    }

    public static int intervalTicks(int configuredBase, int eligiblePlayerCount, int targetFear, int maximumFear) {
        if (configuredBase < MIN_INTERVAL_TICKS || configuredBase > MAX_INTERVAL_TICKS
                || eligiblePlayerCount < 0 || targetFear < 0 || maximumFear < 1
                || targetFear > maximumFear) {
            throw new IllegalArgumentException("Invalid encounter scheduler input.");
        }
        if (eligiblePlayerCount == 0) {
            return boundedMultiply(configuredBase, 4);
        }
        if ((long) targetFear * 4L >= (long) maximumFear * 3L) {
            return Math.max(MIN_INTERVAL_TICKS, configuredBase / 2);
        }
        if ((long) targetFear * 4L <= maximumFear) {
            return boundedMultiply(configuredBase, 2);
        }
        return configuredBase;
    }

    private static int boundedMultiply(int interval, int multiplier) {
        return (int) Math.min(MAX_INTERVAL_TICKS, (long) interval * multiplier);
    }
}
