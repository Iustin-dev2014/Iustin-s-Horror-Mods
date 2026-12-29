package com.iustin.thewatcher.persistence;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;

public final class WatcherCoordinator {
    private WatcherCoordinator() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean registerLoadedOrSpawned(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        return WorldStateData.get(serverLevel.getServer()).claimWatcher(entity.getUUID());
    }

    public static boolean release(Entity entity, RemovalReason reason) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(reason, "reason");
        if ((reason != RemovalReason.KILLED && reason != RemovalReason.DISCARDED)
                || !(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        return WorldStateData.get(serverLevel.getServer()).releaseWatcher(entity.getUUID());
    }

    public static Optional<UUID> getActiveWatcherId(MinecraftServer server) {
        return WorldStateData.get(server).getActiveWatcherId();
    }
}
