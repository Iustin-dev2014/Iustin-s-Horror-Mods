package com.iustin.thewatcher.hallucination;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.gamemode.GameModeOwnershipService;
import com.iustin.thewatcher.network.HallucinationPacket;
import com.iustin.thewatcher.network.WatcherNetwork;
import net.minecraft.server.level.ServerPlayer;

public final class HallucinationService {
    private static final String NEXT_HALLUCINATION_KEY = "the_watcher_next_hallucination";

    private HallucinationService() {
        throw new IllegalStateException("Utility class");
    }

    public static void evaluate(ServerPlayer player, int fear, WatcherEntity nearestWatcher) {
        if (!WatcherConfig.SERVER.hallucinationsEnabled.get()
                || fear < WatcherConfig.SERVER.hallucinationMinimumFear.get()) {
            return;
        }

        boolean audioEnabled = WatcherConfig.SERVER.audioEffectsEnabled.get();
        boolean cameraEnabled = WatcherConfig.SERVER.cameraEffectsEnabled.get();
        if (!audioEnabled && !cameraEnabled) {
            return;
        }

        long gameTime = player.serverLevel().getGameTime();
        long nextAllowed = player.getPersistentData().getLong(NEXT_HALLUCINATION_KEY);
        if (gameTime < nextAllowed) {
            return;
        }

        int interval = WatcherConfig.SERVER.hallucinationIntervalTicks.get();
        player.getPersistentData().putLong(NEXT_HALLUCINATION_KEY, gameTime + interval);

        int chance = Math.min(80, 15 + (fear * 65 / WatcherConfig.SERVER.maximumFear.get()));
        if (player.getRandom().nextInt(100) >= chance) {
            return;
        }

        HallucinationType[] types = HallucinationType.values();
        HallucinationType selected = types[player.getRandom().nextInt(types.length)];
        int duration = 40 + Math.min(160, fear * 2);
        float intensity = Math.max(0.15F, Math.min(1.0F, fear
                / (float) WatcherConfig.SERVER.maximumFear.get()));
        WatcherNetwork.sendToPlayer(
                player,
                new HallucinationPacket(selected, duration, intensity, audioEnabled, cameraEnabled)
        );
        GameModeOwnershipService.onHallucination(player, nearestWatcher);
    }
}
