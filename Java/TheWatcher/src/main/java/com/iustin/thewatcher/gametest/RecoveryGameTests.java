package com.iustin.thewatcher.gametest;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.persistence.RecoveryJournalData;
import com.iustin.thewatcher.persistence.RecoveryService;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheWatcher.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecoveryGameTests {
    private RecoveryGameTests() {
        throw new IllegalStateException("Game test class");
    }

    @GameTest(template = "empty", templateNamespace = TheWatcher.MOD_ID, timeoutTicks = 40)
    public static void validatesBlockRecoveryAndConflictPreservation(GameTestHelper helper) {
        BlockPos safeRelative = new BlockPos(1, 2, 1);
        BlockPos safePosition = helper.absolutePos(safeRelative);
        BlockPos conflictRelative = new BlockPos(2, 2, 2);
        BlockPos conflictPosition = helper.absolutePos(conflictRelative);

        // GameTest runs may reuse the same SavedData world between invocations.
        // Remove only this test's known positions so a previous intentional
        // conflict does not poison the next run.
        RecoveryJournalData journal = RecoveryJournalData.get(helper.getLevel().getServer());
        journal.blockEntries().stream()
                .filter(entry -> entry.dimension().equals(helper.getLevel().dimension().location()))
                .filter(entry -> entry.position().equals(safePosition) || entry.position().equals(conflictPosition))
                .map(RecoveryJournalData.BlockMutationEntry::id)
                .toList()
                .forEach(journal::removeBlockEntry);
        helper.setBlock(safeRelative, Blocks.OAK_TRAPDOOR.defaultBlockState());
        var openedTrapdoor = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(BlockStateProperties.OPEN, true);
        int applied = RecoveryService.applyBlockMutations(
                helper.getLevel(),
                List.of(new RecoveryService.BlockMutationRequest(safePosition, openedTrapdoor))
        );
        helper.assertTrue(applied == 1, "Expected exactly one safe trapdoor mutation to be applied.");
        helper.assertBlockProperty(safeRelative, BlockStateProperties.OPEN, true);
        RecoveryService.recover(helper.getLevel().getServer());
        helper.assertBlockProperty(safeRelative, BlockStateProperties.OPEN, false);

        helper.setBlock(conflictRelative, Blocks.OAK_TRAPDOOR.defaultBlockState());
        RecoveryService.applyBlockMutations(
                helper.getLevel(),
                List.of(new RecoveryService.BlockMutationRequest(conflictPosition, openedTrapdoor))
        );
        helper.setBlock(conflictRelative, Blocks.GOLD_BLOCK);
        RecoveryService.recover(helper.getLevel().getServer());

        RecoveryJournalData.BlockMutationEntry conflict = RecoveryJournalData.get(helper.getLevel().getServer())
                .blockEntries()
                .stream()
                .filter(entry -> entry.position().equals(conflictPosition))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Expected a persisted block recovery conflict."));
        helper.assertTrue(conflict.conflict(), "Expected an externally changed block to be marked as a conflict.");
        helper.assertBlockPresent(Blocks.GOLD_BLOCK, conflictRelative);
        helper.succeed();
    }
}
