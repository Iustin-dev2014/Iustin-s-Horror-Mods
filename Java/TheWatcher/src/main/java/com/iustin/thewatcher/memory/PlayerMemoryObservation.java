package com.iustin.thewatcher.memory;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

public record PlayerMemoryObservation(
        ObservationType type,
        ResourceLocation dimension,
        BlockPos position,
        long gameTime,
        String detail
) {
    public static final int MAX_DETAIL_LENGTH = 128;

    public PlayerMemoryObservation {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(position, "position");
        if (gameTime < 0L) {
            throw new IllegalArgumentException("gameTime must not be negative");
        }
        if (position.getY() < -2048 || position.getY() > 2048) {
            throw new IllegalArgumentException("Observation Y coordinate is outside supported world bounds");
        }
        String normalizedDetail = detail == null ? "" : detail.strip();
        if (normalizedDetail.length() > MAX_DETAIL_LENGTH) {
            normalizedDetail = normalizedDetail.substring(0, MAX_DETAIL_LENGTH);
        }
        detail = normalizedDetail;
    }
}
