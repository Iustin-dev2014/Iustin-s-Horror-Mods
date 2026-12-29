package com.iustin.thewatcher.fear;

public record FearLevel(int value, int maximum) {
    public static final int MIN_VALUE = 0;
    public static final int DEFAULT_MAXIMUM = 100;

    public FearLevel {
        if (maximum < 1) {
            throw new IllegalArgumentException("Maximum Fear must be positive.");
        }
        value = Math.max(MIN_VALUE, Math.min(maximum, value));
    }

    public FearLevel(int value) {
        this(value, DEFAULT_MAXIMUM);
    }

    public FearLevel increase(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Fear increase must not be negative.");
        }
        return new FearLevel(value + amount, maximum);
    }

    public FearLevel decrease(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Fear decrease must not be negative.");
        }
        return new FearLevel(value - amount, maximum);
    }

    public double normalized() {
        return value / (double) maximum;
    }
}
