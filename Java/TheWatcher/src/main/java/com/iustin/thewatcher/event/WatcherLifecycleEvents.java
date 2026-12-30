package com.iustin.thewatcher.event;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.persistence.RecoveryService;
import com.iustin.thewatcher.persistence.WatcherCoordinator;
import com.iustin.thewatcher.persistence.WorldStateData;
import com.iustin.thewatcher.ritual.RitualService;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod.EventBusSubscriber(modid = TheWatcher.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WatcherLifecycleEvents {
    private static final Logger LOGGER = LogUtils.getLogger();

    private WatcherLifecycleEvents() {
        throw new IllegalStateException("Event subscriber");
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        WatcherCoordinator.getActiveWatcherId(event.getServer());
        RecoveryService.recover(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        RecoveryService.recover(event.getServer());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            RecoveryService.recoverGameMode(player);
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            RecoveryService.recoverChunk(serverLevel, event.getChunk().getPos());
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof WatcherEntity watcher)
                || !(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }

        if (RitualService.isWatcherBanishmentActive(serverLevel.getServer(), watcher.getUUID())) {
            WorldStateData.get(serverLevel.getServer()).releaseWatcher(watcher.getUUID());
            event.setCanceled(true);
            LOGGER.debug(
                    "Rejected banished Watcher {} until its persisted banishment deadline.",
                    watcher.getUUID()
            );
            return;
        }

        if (!WatcherCoordinator.registerLoadedOrSpawned(watcher)) {
            event.setCanceled(true);
            LOGGER.warn(
                    "Rejected duplicate Watcher entity {} in dimension {}. The canonical Watcher is {}.",
                    watcher.getUUID(),
                    serverLevel.dimension().location(),
                    WatcherCoordinator.getActiveWatcherId(serverLevel.getServer()).orElse(null)
            );
        }
    }
}
