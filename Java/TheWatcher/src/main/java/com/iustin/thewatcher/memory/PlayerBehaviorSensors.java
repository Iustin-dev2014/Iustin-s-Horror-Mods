package com.iustin.thewatcher.memory;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.config.WatcherConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Collects bounded, server-authoritative behavioral observations.
 * No client data is trusted and no world access is performed asynchronously.
 */
@Mod.EventBusSubscriber(modid = TheWatcher.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlayerBehaviorSensors {
    private static final int ROUTE_SAMPLE_INTERVAL_TICKS = 200;
    private static final int AREA_SAMPLE_INTERVAL_TICKS = 1200;
    private static final int HIDING_SAMPLE_INTERVAL_TICKS = 100;

    private PlayerBehaviorSensors() {
        throw new IllegalStateException("Event subscriber");
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END
                && event.getServer().overworld().getGameTime() % 1200L == 0L) {
            PlayerMemoryService.pruneExpired(
                    event.getServer(),
                    event.getServer().overworld().getGameTime()
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || !WatcherConfig.SERVER.enabled.get()
                || !WatcherConfig.SERVER.memorySensorsEnabled.get()) {
            return;
        }

        int tickCount = player.tickCount;
        long gameTime = player.serverLevel().getServer().overworld().getGameTime();
        if (SensorSamplingPolicy.shouldSample(tickCount, ROUTE_SAMPLE_INTERVAL_TICKS)) {
            record(player, ObservationType.ROUTE_POINT, player.blockPosition(), gameTime, "movement");
        }

        if (SensorSamplingPolicy.shouldSample(tickCount, AREA_SAMPLE_INTERVAL_TICKS)) {
            BlockPos areaCenter = new BlockPos(
                    player.blockPosition().getX() >> 4 << 4,
                    player.blockPosition().getY(),
                    player.blockPosition().getZ() >> 4 << 4
            );
            record(player, ObservationType.FREQUENT_AREA, areaCenter, gameTime, "visited_chunk");
        }

        if (SensorSamplingPolicy.shouldSample(tickCount, HIDING_SAMPLE_INTERVAL_TICKS)
                && SensorSamplingPolicy.shouldRecordHiding(
                        player.isCrouching(),
                        player.getDeltaMovement().horizontalDistanceSqr()
                )) {
            record(player, ObservationType.HIDING_LOCATION, player.blockPosition(), gameTime, "crouched_stationary");
        }
    }

    @SubscribeEvent
    public static void onPlayerSleep(PlayerSleepInBedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !WatcherConfig.SERVER.enabled.get()
                || !WatcherConfig.SERVER.memorySensorsEnabled.get()
                || event.getOptionalPos().isEmpty()) {
            return;
        }
        BlockPos bedPosition = event.getOptionalPos().orElseThrow();
        long gameTime = player.serverLevel().getServer().overworld().getGameTime();
        record(player, ObservationType.SLEEPING_LOCATION, bedPosition, gameTime, "bed");
        record(player, ObservationType.BASE_LOCATION, bedPosition, gameTime, "sleeping_base_candidate");
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)
                || !WatcherConfig.SERVER.enabled.get()
                || !WatcherConfig.SERVER.memorySensorsEnabled.get()) {
            return;
        }
        record(
                player,
                ObservationType.PLAYER_ACTION,
                event.getPos(),
                player.serverLevel().getServer().overworld().getGameTime(),
                "block_break"
        );
    }

    @SubscribeEvent
    public static void onBlockInteraction(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !WatcherConfig.SERVER.enabled.get()
                || !WatcherConfig.SERVER.memorySensorsEnabled.get()) {
            return;
        }
        record(
                player,
                ObservationType.PLAYER_ACTION,
                event.getPos(),
                player.serverLevel().getGameTime(),
                "block_interaction"
        );
    }

    private static void record(
            ServerPlayer player,
            ObservationType type,
            BlockPos position,
            long gameTime,
            String detail
    ) {
        PlayerMemoryService.record(
                player.serverLevel().getServer(),
                player.getUUID(),
                type,
                player.serverLevel().dimension().location(),
                position,
                gameTime,
                detail
        );
    }
}
