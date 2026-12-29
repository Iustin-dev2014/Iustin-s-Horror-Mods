package com.iustin.thewatcher.admin;

import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.encounter.EncounterDirector;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.persistence.RecoveryService;
import java.util.UUID;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** OP4 authorization boundary for administrative Watcher control operations. */
public final class WatcherAdminService {
    public static final int REQUIRED_PERMISSION_LEVEL = AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL;

    private WatcherAdminService() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean overrideAiState(ServerPlayer actor, WatcherEntity watcher, WatcherState state) {
        Objects.requireNonNull(watcher, "watcher");
        Objects.requireNonNull(state, "state");
        requireAdministrator(actor);
        if (!(watcher.level() instanceof ServerLevel level)
                || level.getServer() != actor.serverLevel().getServer()) {
            throw new IllegalArgumentException("The Watcher must belong to the actor's server.");
        }
        return watcher.administratorOverride(actor, state, level.getGameTime());
    }

    public static void pinTarget(ServerPlayer actor, ServerPlayer target) {
        Objects.requireNonNull(target, "target");
        requireAdministrator(actor);
        if (target.serverLevel().getServer() != actor.serverLevel().getServer()) {
            throw new IllegalArgumentException("The target must belong to the actor's server.");
        }
        EncounterDirector.pinAdministratorTarget(actor, target.getUUID());
    }

    public static void clearPinnedTarget(ServerPlayer actor) {
        requireAdministrator(actor);
        EncounterDirector.clearAdministratorTarget(actor);
    }

    public static boolean resolveGameModeConflict(
            ServerPlayer actor,
            ServerPlayer target,
            boolean forceRestoreOriginal
    ) {
        requireAdministrator(actor);
        return RecoveryService.resolveGameModeConflict(actor, target, forceRestoreOriginal);
    }

    public static boolean resolveBlockConflict(
            ServerPlayer actor,
            UUID journalEntryId,
            boolean forceRestoreOriginal
    ) {
        requireAdministrator(actor);
        return RecoveryService.resolveBlockConflict(actor, journalEntryId, forceRestoreOriginal);
    }

    private static void requireAdministrator(ServerPlayer actor) {
        Objects.requireNonNull(actor, "actor");
        if (actor.level().isClientSide || !AdminPermissionPolicy.isAuthorized(
                actor.hasPermissions(REQUIRED_PERMISSION_LEVEL) ? REQUIRED_PERMISSION_LEVEL : 0
        )) {
            throw new SecurityException("The Watcher Control Panel requires permission level 4.");
        }
    }
}
