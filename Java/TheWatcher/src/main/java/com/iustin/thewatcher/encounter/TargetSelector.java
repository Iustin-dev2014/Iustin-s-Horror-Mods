package com.iustin.thewatcher.encounter;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

public final class TargetSelector {
    private TargetSelector() {
        throw new IllegalStateException("Utility class");
    }

    public static Optional<TargetSelection> select(
            Collection<TargetCandidate> candidates,
            UUID administratorTarget,
            ResourceLocation watcherDimension
    ) {
        Objects.requireNonNull(candidates, "candidates");
        Objects.requireNonNull(watcherDimension, "watcherDimension");

        TargetCandidate adaptiveChoice = null;
        TargetCandidate fearChoice = null;

        for (TargetCandidate candidate : candidates) {
            Objects.requireNonNull(candidate, "candidate");
            if (!candidate.eligible() || !watcherDimension.equals(candidate.dimension())) {
                continue;
            }

            if (administratorTarget != null && administratorTarget.equals(candidate.playerId())) {
                return Optional.of(new TargetSelection(candidate, TargetSelection.Source.ADMINISTRATOR));
            }

            if (candidate.adaptiveScore().isPresent()
                    && (adaptiveChoice == null || compareAdaptive(candidate, adaptiveChoice) > 0)) {
                adaptiveChoice = candidate;
            }

            if (fearChoice == null || compareFear(candidate, fearChoice) > 0) {
                fearChoice = candidate;
            }
        }

        if (adaptiveChoice != null) {
            return Optional.of(new TargetSelection(adaptiveChoice, TargetSelection.Source.ADAPTIVE_AI));
        }
        if (fearChoice != null) {
            return Optional.of(new TargetSelection(fearChoice, TargetSelection.Source.HIGHEST_FEAR));
        }
        return Optional.empty();
    }

    private static int compareAdaptive(TargetCandidate left, TargetCandidate right) {
        int scoreComparison = Double.compare(
                left.adaptiveScore().orElseThrow(),
                right.adaptiveScore().orElseThrow()
        );
        if (scoreComparison != 0) {
            return scoreComparison;
        }
        return compareFear(left, right);
    }

    private static int compareFear(TargetCandidate left, TargetCandidate right) {
        int fearComparison = Integer.compare(left.fear(), right.fear());
        if (fearComparison != 0) {
            return fearComparison;
        }
        return -left.playerId().compareTo(right.playerId());
    }
}
