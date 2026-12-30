package com.iustin.thewatcher.fear;

import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.hallucination.HallucinationService;
import com.iustin.thewatcher.network.FearSyncPacket;
import com.iustin.thewatcher.network.WatcherNetwork;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

public final class FearGameplayService {
    private static final String NEXT_FEAR_DECAY_KEY = "the_watcher_next_fear_decay";

    private FearGameplayService() {
        throw new IllegalStateException("Utility class");
    }

    public static void onPlayerLogin(ServerPlayer player) {
        long nextDecay = player.serverLevel().getGameTime()
                + WatcherConfig.SERVER.fearDecayIntervalTicks.get();
        player.getPersistentData().putLong(NEXT_FEAR_DECAY_KEY, nextDecay);
    }

    public static void tick(ServerPlayer player) {
        if (player.tickCount % 20 != 0) {
            return;
        }

        int maximumFear = WatcherConfig.SERVER.maximumFear.get();
        if (!WatcherConfig.SERVER.enabled.get()) {
            WatcherNetwork.sendToPlayer(player, new FearSyncPacket(
                    FearService.getFear(player.serverLevel().getServer(), player.getUUID()).value(),
                    maximumFear,
                    false
            ));
            return;
        }

        int searchRadius = Math.max(
                WatcherConfig.SERVER.fearProximityRadius.get(),
                WatcherConfig.SERVER.hallucinationRadius.get()
        );
        AABB searchArea = player.getBoundingBox().inflate(searchRadius);
        List<WatcherEntity> watchers = player.serverLevel().getEntitiesOfClass(
                WatcherEntity.class,
                searchArea,
                watcher -> watcher.isAlive() && !watcher.isRemoved()
        );
        WatcherEntity nearest = watchers.stream()
                .min((left, right) -> Double.compare(
                        player.distanceToSqr(left),
                        player.distanceToSqr(right)
                ))
                .orElse(null);

        long gameTime = player.serverLevel().getGameTime();
        boolean nearby = nearest != null
                && player.distanceToSqr(nearest)
                <= square(WatcherConfig.SERVER.fearProximityRadius.get());
        boolean visible = nearby && nearest.hasLineOfSight(player);
        boolean hunting = nearby && (
                nearest.getCurrentState() == WatcherState.HUNTING
                        || nearest.getCurrentState() == WatcherState.ATTACK
        );

        FearLevel fear = FearService.getFear(player.serverLevel().getServer(), player.getUUID());
        if (nearby) {
            int gain = FearProgressionPolicy.nearbyGain(
                    WatcherConfig.SERVER.fearGainPerSecond.get(),
                    WatcherConfig.SERVER.fearSightBonus.get(),
                    WatcherConfig.SERVER.fearHuntBonus.get(),
                    visible,
                    hunting
            );
            if (gain > 0) {
                fear = FearService.increaseFear(
                        player.serverLevel().getServer(),
                        player.getUUID(),
                        gain
                );
            }
            player.getPersistentData().putLong(
                    NEXT_FEAR_DECAY_KEY,
                    gameTime + WatcherConfig.SERVER.fearDecayIntervalTicks.get()
            );
        } else {
            long nextDecay = player.getPersistentData().getLong(NEXT_FEAR_DECAY_KEY);
            if (nextDecay <= 0L) {
                nextDecay = gameTime + WatcherConfig.SERVER.fearDecayIntervalTicks.get();
                player.getPersistentData().putLong(NEXT_FEAR_DECAY_KEY, nextDecay);
            } else if (gameTime >= nextDecay) {
                fear = FearService.setFear(
                        player.serverLevel().getServer(),
                        player.getUUID(),
                        FearProgressionPolicy.safeDecay(fear.value(), maximumFear)
                );
                player.getPersistentData().putLong(
                        NEXT_FEAR_DECAY_KEY,
                        gameTime + WatcherConfig.SERVER.fearDecayIntervalTicks.get()
                );
            }
        }

        boolean hudVisible = WatcherConfig.SERVER.fearHudEnabled.get()
                && nearby
                && fear.value() >= WatcherConfig.SERVER.fearHudThreshold.get();
        WatcherNetwork.sendToPlayer(
                player,
                new FearSyncPacket(fear.value(), maximumFear, hudVisible)
        );

        if (nearest != null
                && player.distanceToSqr(nearest) <= square(WatcherConfig.SERVER.hallucinationRadius.get())) {
            HallucinationService.evaluate(player, fear.value(), nearest);
        }
    }

    private static double square(double value) {
        return value * value;
    }
}
