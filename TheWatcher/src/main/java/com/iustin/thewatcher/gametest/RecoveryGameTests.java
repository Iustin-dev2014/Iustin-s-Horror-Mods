package com.iustin.thewatcher.gametest;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.admin.WatcherAdminService;
import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.persistence.RecoveryJournalData;
import com.iustin.thewatcher.persistence.RecoveryService;
import com.iustin.thewatcher.registry.ModEntities;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheWatcher.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecoveryGameTests {
    private RecoveryGameTests() {
        throw new IllegalStateException("Game test class");
    }

    @GameTest(template = "empty", templateNamespace = TheWatcher.MOD_ID, timeoutTicks = 40)
    public static void validatesRecoveryOwnershipAndAdminAuthorization(GameTestHelper helper) {
        BlockPos safeRelative = new BlockPos(1, 2, 1);
        BlockPos safePosition = helper.absolutePos(safeRelative);
        helper.setBlock(safeRelative, Blocks.STONE);
        int applied = RecoveryService.applyBlockMutations(
                helper.getLevel(),
                List.of(new RecoveryService.BlockMutationRequest(safePosition, Blocks.DIRT.defaultBlockState()))
        );
        helper.assertTrue(applied == 1, "Expected exactly one block mutation to be applied.");
        RecoveryService.recover(helper.getLevel().getServer());
        helper.assertBlockPresent(Blocks.STONE, safeRelative);

        BlockPos conflictRelative = new BlockPos(2, 2, 2);
        BlockPos conflictPosition = helper.absolutePos(conflictRelative);
        helper.setBlock(conflictRelative, Blocks.STONE);
        RecoveryService.applyBlockMutations(
                helper.getLevel(),
                List.of(new RecoveryService.BlockMutationRequest(conflictPosition, Blocks.DIRT.defaultBlockState()))
        );
        helper.setBlock(conflictRelative, Blocks.GOLD_BLOCK);
        RecoveryService.recover(helper.getLevel().getServer());

        RecoveryJournalData journal = RecoveryJournalData.get(helper.getLevel().getServer());
        RecoveryJournalData.BlockMutationEntry blockConflict = journal.blockEntries().stream()
                .filter(entry -> entry.position().equals(conflictPosition))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Expected a persisted block recovery conflict."));
        helper.assertTrue(blockConflict.conflict(), "Expected an externally changed block to be marked as a conflict.");
        helper.assertBlockPresent(Blocks.GOLD_BLOCK, conflictRelative);

        ServerPlayer nonOperator = helper.makeMockServerPlayerInLevel();
        assertRejected(
                helper,
                () -> WatcherAdminService.resolveBlockConflict(nonOperator, blockConflict.id(), false),
                "A non-OP player must not resolve a block recovery conflict."
        );

        GameType original = nonOperator.gameMode.getGameModeForPlayer();
        GameType appliedMode = Arrays.stream(GameType.values())
                .filter(mode -> mode != original)
                .findFirst()
                .orElseThrow();
        GameType externalMode = Arrays.stream(GameType.values())
                .filter(mode -> mode != original && mode != appliedMode)
                .findFirst()
                .orElseThrow();

        helper.assertTrue(
                RecoveryService.applyGameMode(nonOperator, appliedMode),
                "Expected the journaled GameMode operation to apply."
        );
        journal.markAllPending();
        RecoveryService.recoverGameMode(nonOperator);
        helper.assertTrue(
                nonOperator.gameMode.getGameModeForPlayer() == original,
                "Expected the original GameMode to be restored after interruption."
        );

        helper.assertTrue(
                RecoveryService.applyGameMode(nonOperator, appliedMode),
                "Expected a second GameMode operation to apply."
        );
        helper.assertTrue(nonOperator.setGameMode(externalMode), "Expected an external GameMode change to apply.");
        journal.markAllPending();
        RecoveryService.recoverGameMode(nonOperator);
        helper.assertTrue(
                nonOperator.gameMode.getGameModeForPlayer() == externalMode,
                "Recovery must not overwrite an external GameMode change."
        );
        helper.assertTrue(
                journal.getGameModeEntry(nonOperator.getUUID())
                        .map(RecoveryJournalData.GameModeEntry::conflict)
                        .orElse(false),
                "Expected the conflicting GameMode journal entry to remain pending."
        );
        assertRejected(
                helper,
                () -> WatcherAdminService.resolveGameModeConflict(nonOperator, nonOperator, false),
                "A non-OP player must not resolve a GameMode recovery conflict."
        );

        WatcherEntity watcher = helper.spawn(ModEntities.WATCHER.get(), new BlockPos(2, 1, 0));
        assertRejected(
                helper,
                () -> WatcherAdminService.overrideAiState(nonOperator, watcher, WatcherState.HUNTING),
                "A non-OP player must not override Watcher AI state."
        );
        helper.succeed();
    }

    private static void assertRejected(GameTestHelper helper, Runnable operation, String message) {
        boolean rejected = false;
        try {
            operation.run();
        } catch (SecurityException expected) {
            rejected = true;
        }
        helper.assertTrue(rejected, message);
    }
}
