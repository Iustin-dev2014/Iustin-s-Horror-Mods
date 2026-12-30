package com.iustin.thewatcher.manipulation;

import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.fear.FearService;
import com.iustin.thewatcher.persistence.RecoveryService;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;

/**
 * Applies a small, reversible set of environmental changes near the current target.
 * Only unpowered trapdoors and fence gates are eligible; block entities and unloaded chunks are excluded.
 */
public final class WorldManipulationService {
    private static final String NEXT_ATTEMPT_KEY = "the_watcher_next_world_manipulation";
    private static final int MAX_CHANGES_PER_ATTEMPT = 64;
    private static final int MAX_POSITION_SAMPLES = 512;
    private static final Logger LOGGER = LogUtils.getLogger();

    private WorldManipulationService() {
        throw new IllegalStateException("Utility class");
    }

    public static void tick(WatcherEntity watcher) {
        if (watcher == null
                || watcher.level().isClientSide
                || watcher.isRemoved()
                || !WatcherConfig.SERVER.enabled.get()
                || !WatcherConfig.SERVER.worldManipulationEnabled.get()
                || !(watcher.level() instanceof ServerLevel level)
                || !(watcher.getTarget() instanceof ServerPlayer target)
                || target.serverLevel() != level) {
            return;
        }

        WatcherState state = watcher.getCurrentState();
        if (state != WatcherState.STALKING
                && state != WatcherState.HUNTING
                && state != WatcherState.ATTACK) {
            return;
        }

        long gameTime = level.getGameTime();
        long nextAttempt = watcher.getPersistentData().getLong(NEXT_ATTEMPT_KEY);
        if (gameTime < nextAttempt) {
            return;
        }
        watcher.getPersistentData().putLong(
                NEXT_ATTEMPT_KEY,
                gameTime + WatcherConfig.SERVER.worldManipulationIntervalTicks.get()
        );

        int maximumFear = WatcherConfig.SERVER.maximumFear.get();
        int fear = FearService.getFear(level.getServer(), target.getUUID()).value();
        int chance = WatcherConfig.SERVER.worldManipulationChancePercent.get();
        if (!WorldManipulationPolicy.shouldAttempt(
                true,
                fear,
                WatcherConfig.SERVER.worldManipulationMinimumFear.get(),
                target.getRandom().nextInt(100),
                chance
        )) {
            return;
        }

        int configuredMaximum = WatcherConfig.SERVER.maximumWorldChangesPerEvent.get();
        int maximumChanges = Math.min(configuredMaximum, MAX_CHANGES_PER_ATTEMPT);
        if (maximumChanges <= 0) {
            return;
        }

        int radius = WatcherConfig.SERVER.worldManipulationRadius.get();
        int verticalRadius = Math.min(2, radius);
        int sampleCount = Math.min(MAX_POSITION_SAMPLES, maximumChanges * 8);
        Set<BlockPos> visited = new HashSet<>(sampleCount);
        List<RecoveryService.BlockMutationRequest> requests = new ArrayList<>(maximumChanges);

        for (int sample = 0; sample < sampleCount && requests.size() < maximumChanges; sample++) {
            BlockPos position = target.blockPosition().offset(
                    target.getRandom().nextInt(radius * 2 + 1) - radius,
                    target.getRandom().nextInt(verticalRadius * 2 + 1) - verticalRadius,
                    target.getRandom().nextInt(radius * 2 + 1) - radius
            ).immutable();
            if (!visited.add(position) || !level.hasChunkAt(position)) {
                continue;
            }

            BlockState current = level.getBlockState(position);
            BlockState changed = toggledSafeState(current);
            if (changed != null && !current.equals(changed)) {
                requests.add(new RecoveryService.BlockMutationRequest(position, changed));
            }
        }

        if (requests.isEmpty()) {
            return;
        }
        try {
            RecoveryService.applyBlockMutations(level, requests);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            LOGGER.warn(
                    "Skipped a Watcher world-manipulation batch near {} in {}.",
                    target.blockPosition(),
                    level.dimension().location(),
                    exception
            );
        }
    }

    private static BlockState toggledSafeState(BlockState state) {
        if (state.hasBlockEntity()
                || !state.hasProperty(BlockStateProperties.OPEN)
                || !state.hasProperty(BlockStateProperties.POWERED)
                || state.getValue(BlockStateProperties.POWERED)) {
            return null;
        }
        if (!(state.getBlock() instanceof TrapDoorBlock)
                && !(state.getBlock() instanceof FenceGateBlock)) {
            return null;
        }
        return state.setValue(
                BlockStateProperties.OPEN,
                !state.getValue(BlockStateProperties.OPEN)
        );
    }
}
