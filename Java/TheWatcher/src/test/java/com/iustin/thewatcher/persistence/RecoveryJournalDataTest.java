package com.iustin.thewatcher.persistence;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecoveryJournalDataTest {
    @Test
    void roundTripsGameModeConflictWithoutAutomaticRetry() {
        RecoveryJournalData original = new RecoveryJournalData();
        UUID playerId = UUID.randomUUID();
        original.addGameModeEntry(playerId, GameType.SURVIVAL, GameType.SPECTATOR);
        original.markGameModeConflict(playerId);
        original.markAllPending();

        RecoveryJournalData restored = RecoveryJournalData.load(original.save(new CompoundTag()));

        assertEquals(1, restored.gameModeEntries().size());
        RecoveryJournalData.GameModeEntry entry = restored.gameModeEntries().get(0);
        assertEquals(playerId, entry.playerId());
        assertEquals(GameType.SURVIVAL, entry.original());
        assertEquals(GameType.SPECTATOR, entry.applied());
        assertTrue(entry.conflict());
        assertFalse(entry.recoveryPending());
    }

    @Test
    void marksGameModeRecoveryPendingOnlyOnce() {
        RecoveryJournalData data = new RecoveryJournalData();
        UUID playerId = UUID.randomUUID();
        data.addGameModeEntry(playerId, GameType.SURVIVAL, GameType.ADVENTURE);

        assertTrue(data.markGameModePending(playerId));
        assertFalse(data.markGameModePending(playerId));
        assertTrue(data.getGameModeEntry(playerId).orElseThrow().recoveryPending());
    }

    @Test
    void doesNotAutomaticallyRequeueKnownConflicts() {
        RecoveryJournalData data = new RecoveryJournalData();
        UUID playerId = UUID.randomUUID();
        data.addGameModeEntry(playerId, GameType.SURVIVAL, GameType.ADVENTURE);
        data.markGameModeConflict(playerId);
        data.markGameModePending(playerId);
        data.markAllPending();

        RecoveryJournalData.GameModeEntry entry = data.getGameModeEntry(playerId).orElseThrow();
        assertTrue(entry.conflict());
        assertFalse(entry.recoveryPending());
    }

    @Test
    void roundTripsBlockRecoveryIntentAndCopiesNbtPayloads() {
        RecoveryJournalData original = new RecoveryJournalData();
        UUID id = UUID.randomUUID();
        CompoundTag originalState = blockState("minecraft:stone");
        CompoundTag appliedState = blockState("minecraft:dirt");
        original.addBlockEntry(
                id,
                ResourceLocation.tryBuild("minecraft", "overworld"),
                new BlockPos(4, 70, 8),
                originalState,
                appliedState
        );
        original.markAllPending();
        originalState.putString("mutated_after_record", "must_not_leak");

        RecoveryJournalData restored = RecoveryJournalData.load(original.save(new CompoundTag()));

        assertEquals(1, restored.blockEntries().size());
        RecoveryJournalData.BlockMutationEntry entry = restored.blockEntries().get(0);
        assertEquals(id, entry.id());
        assertEquals(new BlockPos(4, 70, 8), entry.position());
        assertEquals(
                blockState("minecraft:stone"),
                entry.originalState()
        );
        assertFalse(entry.conflict());
        assertTrue(entry.recoveryPending());
    }

    @Test
    void refusesDuplicateBlockPositionsAndDuplicatePlayerTransactions() {
        RecoveryJournalData data = new RecoveryJournalData();
        UUID playerId = UUID.randomUUID();
        data.addGameModeEntry(playerId, GameType.SURVIVAL, GameType.CREATIVE);
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class,
                () -> data.addGameModeEntry(playerId, GameType.SURVIVAL, GameType.ADVENTURE)
        );

        ResourceLocation dimension = new ResourceLocation("minecraft", "overworld");
        CompoundTag state = blockState("minecraft:stone");
        data.addBlockEntry(UUID.randomUUID(), dimension, new BlockPos(0, 64, 0), state, state);
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class,
                () -> data.addBlockEntry(UUID.randomUUID(), dimension, new BlockPos(0, 64, 0), state, state)
        );
    }

    private static CompoundTag blockState(String blockId) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", blockId);
        return tag;
    }
}
