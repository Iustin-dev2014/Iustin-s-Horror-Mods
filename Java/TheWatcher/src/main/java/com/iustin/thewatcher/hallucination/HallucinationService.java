package com.iustin.thewatcher.hallucination;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.gamemode.GameModeOwnershipService;
import com.iustin.thewatcher.network.HallucinationPacket;
import com.iustin.thewatcher.network.WatcherNetwork;
import java.util.List;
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

        boolean visualsEnabled = WatcherConfig.SERVER.hallucinationVisualEffectsEnabled.get();
        boolean audioEnabled = WatcherConfig.SERVER.audioEffectsEnabled.get();
        boolean cameraEnabled = WatcherConfig.SERVER.cameraEffectsEnabled.get();
        if (!visualsEnabled && !audioEnabled && !cameraEnabled) {
            return;
        }

        List<HallucinationType> enabledTypes = HallucinationPolicy.enabledTypes(
                WatcherConfig.SERVER.hallucinationDistantFootstepsEnabled.get(),
                WatcherConfig.SERVER.hallucinationWhispersEnabled.get(),
                WatcherConfig.SERVER.hallucinationFalseSilhouetteEnabled.get(),
                WatcherConfig.SERVER.hallucinationPeripheralMovementEnabled.get(),
                WatcherConfig.SERVER.hallucinationCameraDistortionEnabled.get(),
                WatcherConfig.SERVER.hallucinationShadowGlitchEnabled.get()
        );
        if (enabledTypes.isEmpty()) {
            return;
        }

        long gameTime = player.serverLevel().getGameTime();
        long nextAllowed = player.getPersistentData().getLong(NEXT_HALLUCINATION_KEY);
        if (gameTime < nextAllowed) {
            return;
        }

        int interval = WatcherConfig.SERVER.hallucinationIntervalTicks.get();
        player.getPersistentData().putLong(NEXT_HALLUCINATION_KEY, gameTime + interval);

        int maximumFear = WatcherConfig.SERVER.maximumFear.get();
        int chance = Math.min(80, 15 + (fear * 65 / maximumFear));
        if (player.getRandom().nextInt(100) >= chance) {
            return;
        }

        HallucinationType selected = HallucinationPolicy.select(
                enabledTypes,
                player.getRandom().nextInt(enabledTypes.size())
        );
        int duration = 40 + Math.min(160, fear * 2);
        float intensity = Math.max(0.15F, Math.min(1.0F, fear / (float) maximumFear));
        WatcherNetwork.sendToPlayer(
                player,
                new HallucinationPacket(
                        selected,
                        duration,
                        intensity,
                        visualsEnabled,
                        audioEnabled,
                        cameraEnabled
                )
        );
        GameModeOwnershipService.onHallucination(player, nearestWatcher);
    }
}
