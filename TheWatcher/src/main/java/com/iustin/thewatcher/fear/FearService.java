package com.iustin.thewatcher.fear;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.persistence.PlayerFearData;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

public final class FearService {
    private FearService() {
        throw new IllegalStateException("Utility class");
    }

    public static FearLevel getFear(MinecraftServer server, UUID playerId) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(playerId, "playerId");
        int maximum = WatcherConfig.SERVER.maximumFear.get();
        return new FearLevel(PlayerFearData.get(server).getFearValue(playerId), maximum);
    }

    public static FearLevel setFear(MinecraftServer server, UUID playerId, int value) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(playerId, "playerId");
        int maximum = WatcherConfig.SERVER.maximumFear.get();
        FearLevel boundedFear = new FearLevel(value, maximum);
        PlayerFearData.get(server).setFearValue(playerId, boundedFear.value());
        return boundedFear;
    }

    public static FearLevel increaseFear(MinecraftServer server, UUID playerId, int amount) {
        return setFear(server, playerId, getFear(server, playerId).increase(amount).value());
    }

    public static FearLevel decreaseFear(MinecraftServer server, UUID playerId, int amount) {
        return setFear(server, playerId, getFear(server, playerId).decrease(amount).value());
    }
}
