package com.iustin.thewatcher.fear;

public record FearLevel(int value) {
    public static final int MIN_VALUE = 0;
    public static final int MAX_VALUE = 100;

    public FearLevel {
        value = Math.max(MIN_VALUE, Math.min(MAX_VALUE, value));
    }

    public FearLevel increase(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Fear increase must not be negative.");
        }
        return new FearLevel(value + amount);
    }

    public FearLevel decrease(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Fear decrease must not be negative.");
        }
        return new FearLevel(value - amount);
    }

    public double normalized() {
        return value / (double) MAX_VALUE;
    }
}
