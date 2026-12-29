package com.iustin.thewatcher.gametest;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.persistence.RecoveryJournalData;
import com.iustin.thewatcher.persistence.RecoveryService;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
    public static void validatesBlockRecoveryAndConflictPreservation(GameTestHelper helper) {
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
