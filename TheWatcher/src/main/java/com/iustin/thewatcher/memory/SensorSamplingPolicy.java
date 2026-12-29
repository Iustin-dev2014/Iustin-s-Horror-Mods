package com.iustin.thewatcher.memory;

/** Pure sampling rules shared by event handlers and unit tests. */
public final class SensorSamplingPolicy {
    private SensorSamplingPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean shouldSample(int tickCount, int intervalTicks) {
        if (tickCount < 0 || intervalTicks < 1) {
            throw new IllegalArgumentException("Tick count must be non-negative and interval must be positive.");
        }
        return tickCount % intervalTicks == 0;
    }

    public static boolean shouldRecordHiding(boolean crouching, double horizontalSpeedSquared) {
        if (!Double.isFinite(horizontalSpeedSquared) || horizontalSpeedSquared < 0.0D) {
            throw new IllegalArgumentException("Horizontal speed squared must be finite and non-negative.");
        }
        return crouching && horizontalSpeedSquared <= 0.0025D;
    }
}
