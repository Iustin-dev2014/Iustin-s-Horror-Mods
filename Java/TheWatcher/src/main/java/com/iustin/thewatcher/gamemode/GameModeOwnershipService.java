package com.iustin.thewatcher.gamemode;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.fear.FearService;
import com.iustin.thewatcher.persistence.RecoveryJournalData;
import com.iustin.thewatcher.persistence.RecoveryService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Owns temporary GameMode changes applied to the Watcher's current target.
 * Every transition is journaled before it is sent to the client.
 */
public final class GameModeOwnershipService {
    private static final String NEXT_EVALUATION_KEY = "the_watcher_next_gamemode_evaluation";
    private static final String NEXT_RECONCILIATION_KEY = "the_watcher_next_gamemode_reconciliation";
    private static final String RECONCILIATION_CURSOR_KEY = "the_watcher_gamemode_reconciliation_cursor";
    private static final int RECONCILIATION_INTERVAL_TICKS = 20;
    private static final int MAX_RECONCILIATIONS_PER_TICK = 64;
    private static final String EXPIRES_AT_KEY = "the_watcher_gamemode_expires_at";
    private static final String OWNER_KEY = "the_watcher_gamemode_owner";
    private static final String HALLUCINATION_TRIGGER_KEY = "the_watcher_gamemode_hallucination_trigger";

    private GameModeOwnershipService() {
        throw new IllegalStateException("Utility class");
    }

    public static void tick(WatcherEntity watcher) {
        Objects.requireNonNull(watcher, "watcher");
        if (watcher.level().isClientSide
                || watcher.isRemoved()
                || !WatcherConfig.SERVER.enabled.get()
                || !WatcherConfig.SERVER.gameModeManipulationEnabled.get()
                || watcher.getCurrentState() == WatcherState.DISAPPEARING
                || !(watcher.level() instanceof ServerLevel level)) {
            return;
        }

        MinecraftServer server = level.getServer();
        long gameTime = server.overworld().getGameTime();
        long nextReconciliation = watcher.getPersistentData().getLong(NEXT_RECONCILIATION_KEY);
        if (gameTime < nextReconciliation) {
            return;
        }
        watcher.getPersistentData().putLong(
                NEXT_RECONCILIATION_KEY,
                gameTime + RECONCILIATION_INTERVAL_TICKS
        );

        ServerPlayer target = watcher.getTarget() instanceof ServerPlayer player && player.serverLevel() == level
                ? player
                : null;
        if (restoreInactiveOwnerships(watcher, server, target, gameTime)) {
            return;
        }
        if (target == null) {
            return;
        }

        RecoveryJournalData journal = RecoveryJournalData.get(server);
        if (journal.getGameModeEntry(target.getUUID()).isPresent()) {
            return;
        }

        long nextEvaluation = target.getPersistentData().getLong(NEXT_EVALUATION_KEY);
        if (gameTime < nextEvaluation) {
            return;
        }
        target.getPersistentData().putLong(
                NEXT_EVALUATION_KEY,
                gameTime + WatcherConfig.SERVER.gameModeEvaluationIntervalTicks.get()
        );

        int fear = FearService.getFear(server, target.getUUID()).value();
        boolean hallucinationTriggered = target.getPersistentData().getBoolean(HALLUCINATION_TRIGGER_KEY);
        target.getPersistentData().remove(HALLUCINATION_TRIGGER_KEY);
        int randomRoll = target.getRandom().nextInt(100);
        boolean shouldTrigger = GameModeTriggerPolicy.shouldTrigger(
                fear,
                WatcherConfig.SERVER.gameModeMinimumFear.get(),
                WatcherConfig.SERVER.gameModeFearTriggerEnabled.get(),
                hallucinationTriggered,
                WatcherConfig.SERVER.gameModeHallucinationTriggerEnabled.get(),
                randomRoll,
                WatcherConfig.SERVER.gameModeRandomChancePercent.get()
        );
        if (!shouldTrigger) {
            return;
        }

        List<GameType> destinations = allowedDestinations();
        destinations.remove(target.gameMode.getGameModeForPlayer());
        if (destinations.isEmpty()) {
            return;
        }

        GameType destination = destinations.get(target.getRandom().nextInt(destinations.size()));
        if (RecoveryService.applyGameMode(target, destination)) {
            target.getPersistentData().putLong(
                    EXPIRES_AT_KEY,
                    gameTime + WatcherConfig.SERVER.gameModeEffectDurationTicks.get()
            );
            target.getPersistentData().putString(OWNER_KEY, watcher.getUUID().toString());
        }
    }

    public static boolean ownsCurrentMode(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        return RecoveryJournalData.get(player.serverLevel().getServer())
                .getGameModeEntry(player.getUUID())
                .filter(entry -> !entry.conflict()
                        && entry.applied() == player.gameMode.getGameModeForPlayer()
                        && !player.getPersistentData().getString(OWNER_KEY).isBlank())
                .isPresent();
    }

    public static void onHallucination(ServerPlayer player, WatcherEntity watcher) {
        Objects.requireNonNull(player, "player");
        if (watcher != null
                && watcher.level() == player.level()
                && watcher.getTarget() == player
                && WatcherConfig.SERVER.gameModeManipulationEnabled.get()
                && WatcherConfig.SERVER.gameModeHallucinationTriggerEnabled.get()) {
            player.getPersistentData().putBoolean(HALLUCINATION_TRIGGER_KEY, true);
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        MinecraftServer server = player.serverLevel().getServer();
        RecoveryService.markGameModeRestorePending(server, player.getUUID());
        clearOwnershipMarkers(player);
    }

    public static void clearOwnershipMarkers(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        player.getPersistentData().remove(EXPIRES_AT_KEY);
        player.getPersistentData().remove(OWNER_KEY);
        player.getPersistentData().remove(HALLUCINATION_TRIGGER_KEY);
    }

    private static boolean restoreInactiveOwnerships(
            WatcherEntity watcher,
            MinecraftServer server,
            ServerPlayer currentTarget,
            long gameTime
    ) {
        List<RecoveryJournalData.GameModeEntry> entries = RecoveryJournalData.get(server).gameModeEntries();
        if (entries.isEmpty()) {
            watcher.getPersistentData().putInt(RECONCILIATION_CURSOR_KEY, 0);
            return false;
        }

        int cursor = watcher.getPersistentData().getInt(RECONCILIATION_CURSOR_KEY);
        if (cursor < 0 || cursor >= entries.size()) {
            cursor = 0;
        }
        int inspectedEntries = Math.min(MAX_RECONCILIATIONS_PER_TICK, entries.size());
        boolean restoredCurrentTarget = false;
        for (int index = 0; index < inspectedEntries; index++) {
            RecoveryJournalData.GameModeEntry entry = entries.get((cursor + index) % entries.size());
            if (entry.conflict()) {
                continue;
            }

            ServerPlayer owner = server.getPlayerList().getPlayer(entry.playerId());
            boolean isCurrentTarget = currentTarget != null
                    && currentTarget.getUUID().equals(entry.playerId());
            boolean expired = owner == null || gameTime >= owner.getPersistentData().getLong(EXPIRES_AT_KEY);
            if (!isCurrentTarget || expired) {
                RecoveryService.markGameModeRestorePending(server, entry.playerId());
                if (owner != null) {
                    clearOwnershipMarkers(owner);
                }
                restoredCurrentTarget |= isCurrentTarget;
            }
        }
        watcher.getPersistentData().putInt(
                RECONCILIATION_CURSOR_KEY,
                (cursor + inspectedEntries) % entries.size()
        );
        return restoredCurrentTarget;
    }

    private static List<GameType> allowedDestinations() {
        List<GameType> destinations = new ArrayList<>(4);
        if (WatcherConfig.SERVER.gameModeAllowSurvival.get()) {
            destinations.add(GameType.SURVIVAL);
        }
        if (WatcherConfig.SERVER.gameModeAllowAdventure.get()) {
            destinations.add(GameType.ADVENTURE);
        }
        if (WatcherConfig.SERVER.gameModeAllowSpectator.get()) {
            destinations.add(GameType.SPECTATOR);
        }
        if (WatcherConfig.SERVER.gameModeAllowCreative.get()) {
            destinations.add(GameType.CREATIVE);
        }
        return destinations;
    }
}
