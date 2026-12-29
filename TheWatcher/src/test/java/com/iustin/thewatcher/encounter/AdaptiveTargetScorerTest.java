package com.iustin.thewatcher.encounter;

import com.iustin.thewatcher.memory.ObservationType;
import com.iustin.thewatcher.memory.PlayerMemoryObservation;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdaptiveTargetScorerTest {
    private static final ResourceLocation OVERWORLD =
            ResourceLocation.fromNamespaceAndPath("minecraft", "overworld");

    @Test
    void returnsEmptyWhenPlayerHasNoMemory() {
        assertTrue(AdaptiveTargetScorer.score(80, 100, List.of(), 10_000L).isEmpty());
    }

    @Test
    void scoresRecentFearAndActivityWithinZeroToOne() {
        List<PlayerMemoryObservation> memory = List.of(
                observation(1_000L),
                observation(2_000L),
                observation(3_000L),
                observation(4_000L)
        );

        OptionalDouble score = AdaptiveTargetScorer.score(50, 100, memory, 5_000L);

        assertTrue(score.isPresent());
        assertEquals(0.4125D, score.getAsDouble(), 0.000001D);
    }

    @Test
    void ignoresExpiredAndFutureObservations() {
        List<PlayerMemoryObservation> memory = List.of(
                observation(1L),
                observation(60_000L)
        );

        assertTrue(AdaptiveTargetScorer.score(10, 100, memory, 30_001L).isEmpty());
    }

    @Test
    void rejectsFearOutsideConfiguredRange() {
        assertThrows(
                IllegalArgumentException.class,
                () -> AdaptiveTargetScorer.score(101, 100, List.of(observation(1L)), 1L)
        );
    }

    private static PlayerMemoryObservation observation(long gameTime) {
        return new PlayerMemoryObservation(
                ObservationType.PLAYER_ACTION,
                OVERWORLD,
                new BlockPos(0, 64, 0),
                gameTime,
                ""
        );
    }
}
