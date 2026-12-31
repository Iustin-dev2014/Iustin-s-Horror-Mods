package com.iustin.thewatcher.ritual;

public final class RitualProgressPolicy {
    private RitualProgressPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static int afterInterruption(int currentProgress, int requiredTicks, int penaltyPercent) {
        if (currentProgress < 0 || requiredTicks < 1 || penaltyPercent < 0 || penaltyPercent > 100) {
            throw new IllegalArgumentException("Invalid ritual progress or interruption penalty.");
        }
        int penalty = (int) Math.ceil(requiredTicks * (penaltyPercent / 100.0D));
        return Math.max(0, Math.min(requiredTicks, currentProgress) - penalty);
    }

    public static boolean canInterrupt(
            double watcherToChannelerDistanceSquared,
            int interruptionRadius,
            boolean hasLineOfSight
    ) {
        if (!Double.isFinite(watcherToChannelerDistanceSquared)
                || watcherToChannelerDistanceSquared < 0.0D
                || interruptionRadius < 1) {
            throw new IllegalArgumentException("Invalid ritual interruption geometry.");
        }
        return hasLineOfSight
                && watcherToChannelerDistanceSquared <= interruptionRadius * (double) interruptionRadius;
    }
}
