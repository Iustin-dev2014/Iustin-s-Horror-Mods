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

@GameTestHolder(TheWatcher.MOD_ID)
public final class RecoveryGameTests {
    private RecoveryGameTests() {
        throw new IllegalStateException("Game test class");
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", timeoutTicks = 20)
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

    @GameTest(template = "empty", templateNamespace = "minecraft", timeoutTicks = 20)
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
        helper.assertTrue(
                RecoveryService.resolveBlockConflict(helper.getLevel().getServer(), conflict.id(), false),
                "Expected the administrator's keep-current resolution to clear the journal entry."
        );
        helper.succeed();
    }
}
