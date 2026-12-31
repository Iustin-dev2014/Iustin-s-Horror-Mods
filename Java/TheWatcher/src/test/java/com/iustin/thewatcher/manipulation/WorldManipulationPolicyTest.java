package com.iustin.thewatcher.manipulation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WorldManipulationPolicyTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void requiresEnabledFeatureFearThresholdAndSuccessfulRoll() {
        assertTrue(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 34, 35));
        assertFalse(WorldManipulationPolicy.shouldAttempt(false, 100, 55, 0, 100));
        assertFalse(WorldManipulationPolicy.shouldAttempt(true, 54, 55, 0, 100));
        assertFalse(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 35, 35));
    }

    @Test
    void supportsZeroAndOneHundredPercentChanceBoundaries() {
        assertFalse(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 0, 0));
        assertTrue(WorldManipulationPolicy.shouldAttempt(true, 60, 55, 99, 100));
    }

    @Test
    void onlyAllowsUnpoweredTrapdoorAndFenceGateOpenStateToggles() {
        BlockState closedTrapdoor = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(BlockStateProperties.OPEN, false)
                .setValue(BlockStateProperties.POWERED, false);
        BlockState openTrapdoor = closedTrapdoor.setValue(BlockStateProperties.OPEN, true);
        BlockState closedGate = Blocks.OAK_FENCE_GATE.defaultBlockState()
                .setValue(BlockStateProperties.OPEN, false)
                .setValue(BlockStateProperties.POWERED, false);
        BlockState openGate = closedGate.setValue(BlockStateProperties.OPEN, true);
        BlockState poweredTrapdoor = closedTrapdoor.setValue(BlockStateProperties.POWERED, true);
        BlockState openDoor = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(BlockStateProperties.OPEN, true);

        assertTrue(WorldManipulationPolicy.isAllowedTransition(closedTrapdoor, openTrapdoor));
        assertTrue(WorldManipulationPolicy.isAllowedTransition(closedGate, openGate));
        assertFalse(WorldManipulationPolicy.isAllowedTransition(closedTrapdoor, closedTrapdoor));
        assertFalse(WorldManipulationPolicy.isAllowedTransition(
                poweredTrapdoor,
                poweredTrapdoor.setValue(BlockStateProperties.OPEN, true)
        ));
        assertFalse(WorldManipulationPolicy.isAllowedTransition(closedTrapdoor, openDoor));
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> WorldManipulationPolicy.shouldAttempt(true, -1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> WorldManipulationPolicy.shouldAttempt(true, 0, 0, 100, 100));
        assertThrows(IllegalArgumentException.class,
                () -> WorldManipulationPolicy.shouldAttempt(true, 0, 0, 0, -1));
    }
}
