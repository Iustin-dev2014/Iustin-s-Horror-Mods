package com.iustin.thewatcher.event;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.persistence.WatcherCoordinator;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@Mod.EventBusSubscriber(modid = TheWatcher.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WatcherLifecycleEvents {
    private static final Logger LOGGER = LogUtils.getLogger();

    private WatcherLifecycleEvents() {
        throw new IllegalStateException("Event subscriber");
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        WatcherCoordinator.getActiveWatcherId(event.getServer());
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof WatcherEntity watcher)
                || !(event.getLevel() instanceof ServerLevel serverLevel)) {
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
