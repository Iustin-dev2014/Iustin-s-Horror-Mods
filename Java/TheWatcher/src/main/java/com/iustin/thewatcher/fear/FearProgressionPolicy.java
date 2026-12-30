package com.iustin.thewatcher.fear;

public final class FearProgressionPolicy {
    private FearProgressionPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static int nearbyGain(int baseGain, int sightBonus, int huntBonus, boolean visible, boolean hunting) {
        if (baseGain < 0 || sightBonus < 0 || huntBonus < 0) {
            throw new IllegalArgumentException("Fear progression values must not be negative.");
        }
        return Math.addExact(baseGain, Math.addExact(visible ? sightBonus : 0, hunting ? huntBonus : 0));
    }

    public static int safeDecay(int currentFear, int maximumFear) {
        if (maximumFear < 1) {
            throw new IllegalArgumentException("Maximum Fear must be positive.");
        }
        return Math.max(0, Math.min(maximumFear, currentFear) - 1);
    }
}
