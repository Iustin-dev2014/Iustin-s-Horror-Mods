package com.iustin.thewatcher.persistence;

import java.util.Objects;
import net.minecraft.world.level.GameType;

/** Pure decision policy for conflict-safe GameMode restoration. */
public final class GameModeRecoveryPolicy {
    private GameModeRecoveryPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static Decision evaluate(GameType current, RecoveryJournalData.GameModeEntry entry) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(entry, "entry");
        if (current == entry.applied()) {
            return Decision.RESTORE_ORIGINAL;
        }
        if (current == entry.original()) {
            return Decision.CLEAR_ALREADY_RESTORED;
        }
        return Decision.PRESERVE_EXTERNAL_CHANGE;
    }

    public enum Decision {
        RESTORE_ORIGINAL,
        CLEAR_ALREADY_RESTORED,
        PRESERVE_EXTERNAL_CHANGE
    }
}
