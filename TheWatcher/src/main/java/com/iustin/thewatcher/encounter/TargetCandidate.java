package com.iustin.thewatcher.encounter;

import java.util.Objects;
import java.util.OptionalDouble;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;

public record TargetCandidate(
        UUID playerId,
        ResourceLocation dimension,
        GameType gameMode,
        int fear,
        OptionalDouble adaptiveScore,
        boolean eligible
) {
    public static final int MAX_SUPPORTED_FEAR = 1000;

    public TargetCandidate {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(gameMode, "gameMode");
        Objects.requireNonNull(adaptiveScore, "adaptiveScore");
        if (fear < 0 || fear > MAX_SUPPORTED_FEAR) {
            throw new IllegalArgumentException("Fear must be between 0 and " + MAX_SUPPORTED_FEAR + ".");
        }
        if (adaptiveScore.isPresent()) {
            double score = adaptiveScore.getAsDouble();
            if (!Double.isFinite(score) || score < 0.0D || score > 1.0D) {
                throw new IllegalArgumentException("Adaptive score must be finite and between 0 and 1.");
            }
        }
    }
}
