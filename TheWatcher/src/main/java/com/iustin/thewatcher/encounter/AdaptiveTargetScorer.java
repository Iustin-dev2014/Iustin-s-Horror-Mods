package com.iustin.thewatcher.encounter;

import com.iustin.thewatcher.memory.PlayerMemoryObservation;
import java.util.List;
import java.util.OptionalDouble;

public final class AdaptiveTargetScorer {
    private static final long RECENT_MEMORY_WINDOW_TICKS = 24_000L;
    private static final int OBSERVATION_SATURATION_COUNT = 16;
    private static final double FEAR_WEIGHT = 0.65D;
    private static final double ACTIVITY_WEIGHT = 0.35D;

    private AdaptiveTargetScorer() {
        throw new IllegalStateException("Utility class");
    }

    public static OptionalDouble score(
            int fear,
            int maximumFear,
            List<PlayerMemoryObservation> recentObservations,
            long currentGameTime
    ) {
        if (maximumFear < 1 || fear < 0 || fear > maximumFear) {
            throw new IllegalArgumentException("Fear must be within the configured maximum.");
        }
        if (currentGameTime < 0L) {
            throw new IllegalArgumentException("Current game time must not be negative.");
        }
        if (recentObservations == null || recentObservations.isEmpty()) {
            return OptionalDouble.empty();
        }

        int recentActivity = 0;
        for (PlayerMemoryObservation observation : recentObservations) {
            if (observation == null) {
                continue;
            }
            long observationTime = observation.gameTime();
            if (observationTime <= currentGameTime
                    && currentGameTime - observationTime <= RECENT_MEMORY_WINDOW_TICKS) {
                recentActivity++;
            }
        }
        if (recentActivity == 0) {
            return OptionalDouble.empty();
        }

        double fearSignal = fear / (double) maximumFear;
        double activitySignal = Math.min(1.0D, recentActivity / (double) OBSERVATION_SATURATION_COUNT);
        double score = fearSignal * FEAR_WEIGHT + activitySignal * ACTIVITY_WEIGHT;
        return OptionalDouble.of(Math.max(0.0D, Math.min(1.0D, score)));
    }
}
