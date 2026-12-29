package com.iustin.thewatcher.encounter;

import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TargetSelectorTest {
    private static final ResourceLocation OVERWORLD =
            ResourceLocation.fromNamespaceAndPath("minecraft", "overworld");
    private static final ResourceLocation NETHER =
            ResourceLocation.fromNamespaceAndPath("minecraft", "the_nether");

    @Test
    void administratorTargetHasHighestPriority() {
        TargetCandidate adminTarget = candidate(1, OVERWORLD, 10, 0.1D, true);
        TargetCandidate adaptiveTarget = candidate(2, OVERWORLD, 90, 1.0D, true);

        TargetSelection selection = TargetSelector.select(
                List.of(adminTarget, adaptiveTarget),
                adminTarget.playerId(),
                OVERWORLD
        ).orElseThrow();

        assertEquals(adminTarget.playerId(), selection.candidate().playerId());
        assertEquals(TargetSelection.Source.ADMINISTRATOR, selection.source());
    }

    @Test
    void adaptiveAiTakesPriorityOverHighestFear() {
        TargetCandidate adaptiveTarget = candidate(1, OVERWORLD, 20, 0.9D, true);
        TargetCandidate fearfulTarget = candidate(2, OVERWORLD, 100, 0.8D, true);

        TargetSelection selection = TargetSelector.select(
                List.of(fearfulTarget, adaptiveTarget),
                null,
                OVERWORLD
        ).orElseThrow();

        assertEquals(adaptiveTarget.playerId(), selection.candidate().playerId());
        assertEquals(TargetSelection.Source.ADAPTIVE_AI, selection.source());
    }

    @Test
    void highestFearIsFallbackWhenAdaptiveScoresAreUnavailable() {
        TargetCandidate lowFear = candidate(1, OVERWORLD, 15, null, true);
        TargetCandidate highFear = candidate(2, OVERWORLD, 95, null, true);

        TargetSelection selection = TargetSelector.select(
                List.of(lowFear, highFear),
                UUID.randomUUID(),
                OVERWORLD
        ).orElseThrow();

        assertEquals(highFear.playerId(), selection.candidate().playerId());
        assertEquals(TargetSelection.Source.HIGHEST_FEAR, selection.source());
    }

    @Test
    void offlineOrIneligibleAdminTargetFallsBackToAdaptiveSelection() {
        TargetCandidate eligible = candidate(2, OVERWORLD, 40, 0.7D, true);

        TargetSelection selection = TargetSelector.select(
                List.of(eligible),
                UUID.randomUUID(),
                OVERWORLD
        ).orElseThrow();

        assertEquals(eligible.playerId(), selection.candidate().playerId());
        assertEquals(TargetSelection.Source.ADAPTIVE_AI, selection.source());
    }

    @Test
    void candidatesInOtherDimensionsAreTemporarilyIgnored() {
        TargetCandidate netherTarget = candidate(1, NETHER, 100, 1.0D, true);

        assertTrue(TargetSelector.select(List.of(netherTarget), null, OVERWORLD).isEmpty());
    }

    @Test
    void ineligibleCandidatesAreIgnored() {
        TargetCandidate ineligible = candidate(1, OVERWORLD, 100, 1.0D, false);

        assertTrue(TargetSelector.select(List.of(ineligible), null, OVERWORLD).isEmpty());
    }

    @Test
    void acceptsConfiguredFearValuesAboveOneHundred() {
        TargetCandidate highFear = candidate(3, OVERWORLD, 1000, null, true);

        TargetSelection selection = TargetSelector.select(
                List.of(highFear),
                null,
                OVERWORLD
        ).orElseThrow();

        assertEquals(1000, selection.candidate().fear());
    }

    private static TargetCandidate candidate(
            long id,
            ResourceLocation dimension,
            int fear,
            Double adaptiveScore,
            boolean eligible
    ) {
        OptionalDouble score = adaptiveScore == null
                ? OptionalDouble.empty()
                : OptionalDouble.of(adaptiveScore);
        return new TargetCandidate(
                new UUID(0L, id),
                dimension,
                GameType.SURVIVAL,
                fear,
                score,
                eligible
        );
    }
}
