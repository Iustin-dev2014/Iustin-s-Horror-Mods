package com.iustin.thewatcher.memory;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.persistence.PlayerMemoryData;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

public final class PlayerMemoryService {
    private static final long TICKS_PER_DAY = 24_000L;

    private PlayerMemoryService() {
        throw new IllegalStateException("Utility class");
    }

    public static void record(
            MinecraftServer server,
            UUID playerId,
            ObservationType type,
            ResourceLocation dimension,
            BlockPos position,
            long gameTime,
            String detail
    ) {
        Objects.requireNonNull(server, "server");
        PlayerMemoryObservation observation = new PlayerMemoryObservation(
                type,
                dimension,
                position,
                gameTime,
                detail
        );
        PlayerMemoryData data = PlayerMemoryData.get(server);
        data.pruneExpired(gameTime, retentionTicks());
        data.record(playerId, observation, WatcherConfig.SERVER.maximumObservationsPerPlayer.get());
    }

    public static int pruneExpired(MinecraftServer server, long gameTime) {
        Objects.requireNonNull(server, "server");
        return PlayerMemoryData.get(server).pruneExpired(gameTime, retentionTicks());
    }

    private static long retentionTicks() {
        return Math.multiplyExact((long) WatcherConfig.SERVER.memoryRetentionDays.get(), TICKS_PER_DAY);
    }
}
