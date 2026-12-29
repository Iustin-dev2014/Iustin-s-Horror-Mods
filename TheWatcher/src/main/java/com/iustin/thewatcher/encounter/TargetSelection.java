package com.iustin.thewatcher.encounter;

import java.util.Objects;

public record TargetSelection(TargetCandidate candidate, Source source) {
    public TargetSelection {
        Objects.requireNonNull(candidate, "candidate");
        Objects.requireNonNull(source, "source");
    }

    public enum Source {
        ADMINISTRATOR,
        ADAPTIVE_AI,
        HIGHEST_FEAR
    }
}
