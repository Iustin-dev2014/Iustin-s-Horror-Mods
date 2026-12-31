package com.iustin.thewatcher.manipulation;

import java.util.Objects;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Pure policy for bounded world-manipulation attempts. */
public final class WorldManipulationPolicy {
    private WorldManipulationPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean isAllowedTransition(BlockState original, BlockState applied) {
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(applied, "applied");

        SupportedBlockType blockType = original.getBlock() instanceof TrapDoorBlock
                ? SupportedBlockType.TRAPDOOR
                : original.getBlock() instanceof FenceGateBlock
                ? SupportedBlockType.FENCE_GATE
                : SupportedBlockType.OTHER;
        boolean hasRequiredProperties = original.hasProperty(BlockStateProperties.OPEN)
                && original.hasProperty(BlockStateProperties.POWERED)
                && applied.hasProperty(BlockStateProperties.OPEN)
                && applied.hasProperty(BlockStateProperties.POWERED);

        return isAllowedTransition(
                original.hasBlockEntity() || applied.hasBlockEntity(),
                original.getBlock() == applied.getBlock(),
                blockType,
                hasRequiredProperties,
                original.hasProperty(BlockStateProperties.POWERED)
                        && original.getValue(BlockStateProperties.POWERED),
                applied.hasProperty(BlockStateProperties.POWERED)
                        && applied.getValue(BlockStateProperties.POWERED),
                original.hasProperty(BlockStateProperties.OPEN)
                        && original.getValue(BlockStateProperties.OPEN),
                applied.hasProperty(BlockStateProperties.OPEN)
                        && applied.getValue(BlockStateProperties.OPEN)
        );
    }

    static boolean isAllowedTransition(
            boolean hasBlockEntity,
            boolean sameBlock,
            SupportedBlockType blockType,
            boolean hasRequiredProperties,
            boolean originalPowered,
            boolean appliedPowered,
            boolean originalOpen,
            boolean appliedOpen
    ) {
        return !hasBlockEntity
                && sameBlock
                && blockType != SupportedBlockType.OTHER
                && hasRequiredProperties
                && !originalPowered
                && !appliedPowered
                && originalOpen != appliedOpen;
    }

    enum SupportedBlockType {
        TRAPDOOR,
        FENCE_GATE,
        OTHER
    }

    public static boolean shouldAttempt(
            boolean enabled,
            int fear,
            int minimumFear,
            int randomRoll,
            int chancePercent
    ) {
        if (fear < 0 || minimumFear < 0 || randomRoll < 0 || randomRoll > 99
                || chancePercent < 0 || chancePercent > 100) {
            throw new IllegalArgumentException("World manipulation inputs are outside their valid ranges.");
        }
        return enabled && fear >= minimumFear && randomRoll < chancePercent;
    }
}
