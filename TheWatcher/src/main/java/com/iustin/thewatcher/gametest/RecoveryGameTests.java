package com.iustin.thewatcher.gametest;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.persistence.RecoveryJournalData;
import com.iustin.thewatcher.persistence.RecoveryService;
import com.iustin.thewatcher.admin.WatcherAdminService;
import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.registry.ModEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheWatcher.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecoveryGameTests {
    private RecoveryGameTests() {
        throw new IllegalStateException("Game test class");
    }

    @GameTest(template = "empty", templateNamespace = TheWatcher.MOD_ID, timeoutTicks = 20)
    public static void restoresOwnedBlockMutation(GameTestHelper helper) {
        BlockPos position = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.setBlock(position, Blocks.STONE);
        int applied = RecoveryService.applyBlockMutations(
                helper.getLevel(),
                List.of(new RecoveryService.BlockMutationRequest(position, Blocks.DIRT.defaultBlockState()))
        );
        helper.assertTrue(applied == 1, "Expected exactly one block mutation to be applied.");
        helper.assertBlockPresent(Blocks.DIRT, position);

        RecoveryService.recover(helper.getLevel().getServer());

        helper.assertBlockPresent(Blocks.STONE, position);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = TheWatcher.MOD_ID, timeoutTicks = 20)
    public static void preservesBlockChangedByAnotherSystem(GameTestHelper helper) {
        BlockPos position = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.setBlock(position, Blocks.STONE);
        RecoveryService.applyBlockMutations(
                helper.getLevel(),
                List.of(new RecoveryService.BlockMutationRequest(position, Blocks.DIRT.defaultBlockState()))
        );
        helper.setBlock(position, Blocks.GOLD_BLOCK);

        RecoveryService.recover(helper.getLevel().getServer());

        helper.assertBlockPresent(Blocks.GOLD_BLOCK, position);
        RecoveryJournalData journal = RecoveryJournalData.get(helper.getLevel().getServer());
        RecoveryJournalData.BlockMutationEntry conflict = journal.blockEntries().stream()
                .filter(entry -> entry.position().equals(position))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Expected a persisted recovery conflict."));
        helper.assertTrue(conflict.conflict(), "Expected the changed block to be marked as a conflict.");
        ServerPlayer nonOperator = helper.makeMockServerPlayerInLevel();
        boolean resolutionRejected = false;
        try {
            WatcherAdminService.resolveBlockConflict(nonOperator, conflict.id(), false);
        } catch (SecurityException expected) {
            resolutionRejected = true;
        }
        helper.assertTrue(
                resolutionRejected,
                "A non-OP player must not resolve a recovery conflict."
        );
        helper.assertTrue(
                journal.getBlockEntry(conflict.id()).isPresent(),
                "Unauthorized conflict resolution must leave the journal entry intact."
        );
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = TheWatcher.MOD_ID, timeoutTicks = 20)
    public static void restoresGameModeOnlyWhileStillOwned(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GameType original = player.gameMode.getGameModeForPlayer();
        helper.assertTrue(
                RecoveryService.applyGameMode(player, GameType.SPECTATOR),
                "Expected the journaled GameMode operation to apply."
        );
        helper.assertTrue(
                player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR,
                "Expected the requested GameMode to be active."
        );

        RecoveryJournalData.get(helper.getLevel().getServer()).markAllPending();
        RecoveryService.recoverGameMode(player);

        helper.assertTrue(
                player.gameMode.getGameModeForPlayer() == original,
                "Expected the original GameMode to be restored."
        );
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = TheWatcher.MOD_ID, timeoutTicks = 20)
    public static void rejectsUnauthorizedAdministratorOverrides(GameTestHelper helper) {
        ServerPlayer nonOperator = helper.makeMockServerPlayerInLevel();
        var watcher = helper.spawn(ModEntities.WATCHER.get(), new BlockPos(3, 2, 3));
        boolean rejected = false;
        try {
            WatcherAdminService.overrideAiState(nonOperator, watcher, WatcherState.HUNTING);
        } catch (SecurityException expected) {
            rejected = true;
        }
        helper.assertTrue(rejected, "A non-OP player must not override Watcher AI state.");
        helper.succeed();
    }


    @GameTest(template = "empty", templateNamespace = TheWatcher.MOD_ID, timeoutTicks = 20)
    public static void preservesExternalGameModeChangesAndRequiresOp4Resolution(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GameType original = player.gameMode.getGameModeForPlayer();
        GameType applied = java.util.Arrays.stream(GameType.values())
                .filter(mode -> mode != original)
                .findFirst()
                .orElseThrow();
        GameType external = java.util.Arrays.stream(GameType.values())
                .filter(mode -> mode != original && mode != applied)
                .findFirst()
                .orElseThrow();

        helper.assertTrue(
                RecoveryService.applyGameMode(player, applied),
                "Expected the journaled GameMode operation to apply."
        );
        helper.assertTrue(player.setGameMode(external), "Expected an external GameMode change to apply.");
        RecoveryJournalData.get(helper.getLevel().getServer()).markAllPending();
        RecoveryService.recoverGameMode(player);

        helper.assertTrue(
                player.gameMode.getGameModeForPlayer() == external,
                "Recovery must not overwrite an external GameMode change."
        );
        RecoveryJournalData journal = RecoveryJournalData.get(helper.getLevel().getServer());
        helper.assertTrue(
                journal.getGameModeEntry(player.getUUID()).map(RecoveryJournalData.GameModeEntry::conflict)
                        .orElse(false),
                "Expected the conflicting GameMode journal entry to remain pending."
        );

        boolean resolutionRejected = false;
        try {
            WatcherAdminService.resolveGameModeConflict(player, player, false);
        } catch (SecurityException expected) {
            resolutionRejected = true;
        }
        helper.assertTrue(resolutionRejected, "A non-OP player must not resolve a GameMode recovery conflict.");
        helper.succeed();
    }

}
