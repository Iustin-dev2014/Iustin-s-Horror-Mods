package com.iustin.thewatcher.encounter;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.admin.AdminPermissionPolicy;
import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.fear.FearLevel;
import com.iustin.thewatcher.gamemode.GameModeOwnershipService;
import com.iustin.thewatcher.persistence.PlayerFearData;
import com.iustin.thewatcher.persistence.RecoveryService;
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
        if (!WatcherConfig.SERVER.enabled.get()
                || !(watcher.level() instanceof ServerLevel level)
                || watcher.isRemoved()) {
            return;
        }

        WatcherState currentState = watcher.getCurrentState();
        if (currentState == WatcherState.RITUAL_INTERRUPTED
                || currentState == WatcherState.RETREAT
                || currentState == WatcherState.DISAPPEARING) {
            return;
        }

        long gameTime = level.getGameTime();
        if (gameTime < watcher.getNextEncounterEvaluationGameTime()) {
            return;
        }

        MinecraftServer server = level.getServer();
        WorldStateData worldData = WorldStateData.get(server);
        UUID administratorTarget = worldData.getAdministratorTargetId().orElse(null);
        List<TargetCandidate> candidates = collectCandidates(server, level.getGameTime());
        Optional<TargetSelection> selection = TargetSelector.select(
                candidates,
                administratorTarget,
                level.dimension().location()
        );

        if (selection.isEmpty()) {
            if (watcher.getTarget() instanceof ServerPlayer previousTarget) {
                restorePreviousTarget(server, previousTarget);
            }
            if (watcher.getTarget() != null) {
                watcher.setTarget(null);
            }
            scheduleNextEvaluation(watcher, candidates.size(), 0, level.getGameTime());
            return;
        }

        UUID selectedId = selection.orElseThrow().candidate().playerId();
        LivingEntity currentTarget = watcher.getTarget();
        if (!(currentTarget instanceof ServerPlayer currentPlayer)
                || !currentPlayer.getUUID().equals(selectedId)
                || currentPlayer.serverLevel() != level) {
            if (currentTarget instanceof ServerPlayer previousTarget
                    && (!previousTarget.getUUID().equals(selectedId)
                    || previousTarget.serverLevel() != level)) {
                restorePreviousTarget(server, previousTarget);
            }
            ServerPlayer selectedPlayer = server.getPlayerList().getPlayer(selectedId);
            if (selectedPlayer != null && selectedPlayer.serverLevel() == level) {
                watcher.setTarget(selectedPlayer);
            } else {
                watcher.setTarget(null);
            }
        }
        scheduleNextEvaluation(
                watcher,
                candidates.size(),
                selection.orElseThrow().candidate().fear(),
                level.getGameTime()
        );
    }

    private static void scheduleNextEvaluation(
            WatcherEntity watcher,
            int eligiblePlayerCount,
            int targetFear,
            long gameTime
    ) {
        int baseInterval = WatcherConfig.SERVER.spawnIntervalTicks.get();
        int interval = AdaptiveEncounterScheduler.intervalTicks(
                baseInterval,
                eligiblePlayerCount,
                targetFear,
                WatcherConfig.SERVER.maximumFear.get()
        );
        watcher.setNextEncounterEvaluationGameTime(gameTime + interval);
    }

    public static void pinAdministratorTarget(ServerPlayer actor, UUID playerId) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(playerId, "playerId");
        if (actor.level().isClientSide || !AdminPermissionPolicy.isAuthorized(
                actor.hasPermissions(AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL)
                        ? AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL
                        : 0
        )) {
            throw new SecurityException("Pinning a Watcher target requires permission level 4.");
        }
        WorldStateData.get(actor.serverLevel().getServer()).setAdministratorTarget(playerId);
    }

    public static void clearAdministratorTarget(ServerPlayer actor) {
        Objects.requireNonNull(actor, "actor");
        if (actor.level().isClientSide || !actor.hasPermissions(4)) {
            throw new SecurityException("Clearing a Watcher target requires permission level 4.");
        }
        WorldStateData.get(actor.serverLevel().getServer()).clearAdministratorTarget();
    }

    private static List<TargetCandidate> collectCandidates(
            MinecraftServer server,
            long currentGameTime
    ) {
        List<TargetCandidate> candidates = new ArrayList<>();
        int maximumFear = WatcherConfig.SERVER.maximumFear.get();
        PlayerMemoryData memoryData = PlayerMemoryData.get(server);
        PlayerFearData fearData = PlayerFearData.get(server);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!isEligible(player)) {
                continue;
            }

            FearLevel fear = new FearLevel(fearData.getFearValue(player.getUUID()), maximumFear);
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

    private static void restorePreviousTarget(MinecraftServer server, ServerPlayer previousTarget) {
        UUID playerId = previousTarget.getUUID();
        if (server.getPlayerList().getPlayer(playerId) == previousTarget) {
            RecoveryService.restoreGameMode(previousTarget);
        } else {
            RecoveryService.markGameModeRestorePending(server, playerId);
        }
    }

    private static boolean isEligible(ServerPlayer player) {
        if (!player.isAlive()) {
            return false;
        }
        GameType gameMode = player.gameMode.getGameModeForPlayer();
        return gameMode != GameType.SPECTATOR || GameModeOwnershipService.ownsCurrentMode(player);
    }
}
