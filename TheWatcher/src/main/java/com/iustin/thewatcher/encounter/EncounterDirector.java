package com.iustin.thewatcher.encounter;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.fear.FearLevel;
import com.iustin.thewatcher.fear.FearService;
import com.iustin.thewatcher.memory.PlayerMemoryObservation;
import com.iustin.thewatcher.persistence.PlayerMemoryData;
import com.iustin.thewatcher.persistence.WorldStateData;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;

public final class EncounterDirector {
    private static final int MAX_ADAPTIVE_MEMORY_SAMPLES = 64;

    private EncounterDirector() {
        throw new IllegalStateException("Utility class");
    }

    public static void tick(WatcherEntity watcher) {
        Objects.requireNonNull(watcher, "watcher");
        if (!(watcher.level() instanceof ServerLevel level) || watcher.isRemoved()) {
            return;
        }

        int interval = WatcherConfig.SERVER.spawnIntervalTicks.get();
        if (watcher.tickCount % interval != 0) {
            return;
        }

        MinecraftServer server = level.getServer();
        WorldStateData worldData = WorldStateData.get(server);
        UUID administratorTarget = worldData.getAdministratorTargetId().orElse(null);
        List<TargetCandidate> candidates = collectCandidates(server, level, level.getGameTime());
        Optional<TargetSelection> selection = TargetSelector.select(
                candidates,
                administratorTarget,
                level.dimension().location()
        );

        if (selection.isEmpty()) {
            if (watcher.getTarget() != null) {
                watcher.setTarget(null);
            }
            return;
        }

        UUID selectedId = selection.orElseThrow().candidate().playerId();
        LivingEntity currentTarget = watcher.getTarget();
        if (!(currentTarget instanceof ServerPlayer currentPlayer)
                || !currentPlayer.getUUID().equals(selectedId)) {
            ServerPlayer selectedPlayer = server.getPlayerList().getPlayer(selectedId);
            if (selectedPlayer != null && selectedPlayer.serverLevel() == level) {
                watcher.setTarget(selectedPlayer);
            } else {
                watcher.setTarget(null);
            }
        }
    }

    public static void pinAdministratorTarget(MinecraftServer server, UUID playerId) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(playerId, "playerId");
        WorldStateData.get(server).setAdministratorTarget(playerId);
    }

    public static void clearAdministratorTarget(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        WorldStateData.get(server).clearAdministratorTarget();
    }

    private static List<TargetCandidate> collectCandidates(
            MinecraftServer server,
            ServerLevel watcherLevel,
            long currentGameTime
    ) {
        List<TargetCandidate> candidates = new ArrayList<>();
        int maximumFear = WatcherConfig.SERVER.maximumFear.get();
        PlayerMemoryData memoryData = PlayerMemoryData.get(server);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!isEligible(player)) {
                continue;
            }

            FearLevel fear = FearService.getFear(server, player.getUUID());
            List<PlayerMemoryObservation> recentMemory = memoryData.getRecentObservations(
                    player.getUUID(),
                    MAX_ADAPTIVE_MEMORY_SAMPLES
            );
            candidates.add(new TargetCandidate(
                    player.getUUID(),
                    player.serverLevel().dimension().location(),
                    player.gameMode.getGameModeForPlayer(),
                    fear.value(),
                    AdaptiveTargetScorer.score(
                            fear.value(),
                            maximumFear,
                            recentMemory,
                            currentGameTime
                    ),
                    true
            ));
        }
        return candidates;
    }

    private static boolean isEligible(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            return false;
        }
        GameType gameMode = player.gameMode.getGameModeForPlayer();
        return gameMode != GameType.SPECTATOR;
    }
}
