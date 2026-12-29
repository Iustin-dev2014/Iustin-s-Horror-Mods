package com.iustin.thewatcher.persistence;

import java.util.UUID;
import net.minecraft.world.level.GameType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GameModeRecoveryPolicyTest {
    @Test
    void restoresOnlyWhenCurrentModeIsStillTheModAppliedMode() {
        RecoveryJournalData.GameModeEntry entry = new RecoveryJournalData.GameModeEntry(
                UUID.randomUUID(),
                GameType.SURVIVAL,
                GameType.SPECTATOR,
                false,
                true
        );

        assertEquals(
                GameModeRecoveryPolicy.Decision.RESTORE_ORIGINAL,
                GameModeRecoveryPolicy.evaluate(GameType.SPECTATOR, entry)
        );
        assertEquals(
                GameModeRecoveryPolicy.Decision.CLEAR_ALREADY_RESTORED,
                GameModeRecoveryPolicy.evaluate(GameType.SURVIVAL, entry)
        );
        assertEquals(
                GameModeRecoveryPolicy.Decision.PRESERVE_EXTERNAL_CHANGE,
                GameModeRecoveryPolicy.evaluate(GameType.CREATIVE, entry)
        );
    }
}
