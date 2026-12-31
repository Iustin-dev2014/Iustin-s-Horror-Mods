package com.iustin.thewatcher.persistence;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.manipulation.WorldManipulationPolicy;
import com.iustin.thewatcher.admin.AdminPermissionPolicy;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;

/**
 * Applies mutations only after their recovery intent is synchronously flushed to SavedData.
 * Restoration is conditional: an administrator or another mod's later changes are never overwritten silently.
 */
public final class RecoveryService {
    private static final Logger LOGGER = LogUtils.getLogger();

    private RecoveryService() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean applyGameMode(ServerPlayer player, GameType desiredMode) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(desiredMode, "desiredMode");
        if (!WatcherConfig.SERVER.enabled.get()) {
            return false;
        }
        GameType currentMode = player.gameMode.getGameModeForPlayer();
        if (currentMode == desiredMode) {
            return false;
        }

        MinecraftServer server = player.serverLevel().getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        journal.addGameModeEntry(player.getUUID(), currentMode, desiredMode);
        flush(server);
        if (!player.setGameMode(desiredMode)) {
            journal.removeGameModeEntry(player.getUUID());
            flush(server);
            return false;
        }
        return true;
    }

    public static int applyBlockMutations(ServerLevel level, List<BlockMutationRequest> requests) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(requests, "requests");
        if (!WatcherConfig.SERVER.enabled.get() || requests.isEmpty()) {
            return 0;
        }
        int maximum = WatcherConfig.SERVER.maximumWorldChangesPerEvent.get();
        if (requests.size() > maximum) {
            throw new IllegalArgumentException("Block mutation batch exceeds the configured per-event limit.");
        }

        Set<BlockPos> uniquePositions = new HashSet<>();
        List<PreparedBlockMutation> prepared = new ArrayList<>(requests.size());
        for (BlockMutationRequest request : requests) {
            Objects.requireNonNull(request, "request");
            BlockPos position = request.position().immutable();
            if (!uniquePositions.add(position)) {
                throw new IllegalArgumentException("A block mutation batch contains duplicate positions.");
            }
            if (!level.hasChunkAt(position)) {
                throw new IllegalStateException("Refusing to load a chunk implicitly for world manipulation.");
            }
            BlockState original = level.getBlockState(position);
            if (original.hasBlockEntity()
                    || request.appliedState().hasBlockEntity()
                    || level.getBlockEntity(position) != null) {
                throw new IllegalArgumentException(
                        "Block-entity mutations are not supported by the state-only recovery journal."
                );
            }
            if (original.equals(request.appliedState())) {
                continue;
            }
            if (!WorldManipulationPolicy.isAllowedTransition(original, request.appliedState())) {
                throw new IllegalArgumentException(
                        "World manipulation is restricted to toggling unpowered trapdoors and fence gates."
                );
            }
            prepared.add(new PreparedBlockMutation(UUID.randomUUID(), position, original, request.appliedState()));
        }
        if (prepared.isEmpty()) {
            return 0;
        }

        MinecraftServer server = level.getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        for (PreparedBlockMutation mutation : prepared) {
            journal.addBlockEntry(
                    mutation.id(),
                    level.dimension().location(),
                    mutation.position(),
                    NbtUtils.writeBlockState(mutation.originalState()),
                    NbtUtils.writeBlockState(mutation.appliedState())
            );
        }
        flush(server);

        int appliedCount = 0;
        for (PreparedBlockMutation mutation : prepared) {
            if (level.setBlock(mutation.position(), mutation.appliedState(), 3)) {
                appliedCount++;
            } else {
                journal.removeBlockEntry(mutation.id());
            }
        }
        flush(server);
        return appliedCount;
    }

    public static void recover(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        if (!journal.hasPendingEntries()) {
            return;
        }

        journal.markAllPending();
        flush(server);

        for (RecoveryJournalData.GameModeEntry entry : journal.gameModeEntries()) {
            if (!entry.recoveryPending()) {
                continue;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.playerId());
            if (player != null) {
                recoverGameMode(player, journal, entry);
            }
        }

        for (RecoveryJournalData.BlockMutationEntry entry : journal.blockEntries()) {
            if (!entry.recoveryPending()) {
                continue;
            }
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, entry.dimension()));
            if (level == null || !level.hasChunkAt(entry.position())) {
                continue;
            }
            recoverBlock(level, journal, entry);
        }
        flush(server);
    }

    public static void recoverChunk(ServerLevel level, ChunkPos chunkPosition) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(chunkPosition, "chunkPosition");
        MinecraftServer server = level.getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        boolean changed = false;
        for (RecoveryJournalData.BlockMutationEntry entry : journal.blockEntries()) {
            if (entry.recoveryPending()
                    && entry.dimension().equals(level.dimension().location())
                    && new ChunkPos(entry.position()).equals(chunkPosition)) {
                recoverBlock(level, journal, entry);
                changed = true;
            }
        }
        if (changed) {
            flush(server);
        }
    }

    public static void recoverGameMode(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        MinecraftServer server = player.serverLevel().getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        journal.getGameModeEntry(player.getUUID())
                .filter(RecoveryJournalData.GameModeEntry::recoveryPending)
                .ifPresent(entry -> recoverGameMode(player, journal, entry));
        flush(server);
    }

    public static boolean restoreGameMode(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        MinecraftServer server = player.serverLevel().getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        RecoveryJournalData.GameModeEntry entry = journal.getGameModeEntry(player.getUUID()).orElse(null);
        if (entry == null || entry.conflict()) {
            return false;
        }
        journal.markGameModePending(player.getUUID());
        flush(server);
        RecoveryJournalData.GameModeEntry pending = journal.getGameModeEntry(player.getUUID()).orElse(null);
        if (pending == null) {
            return true;
        }
        recoverGameMode(player, journal, pending);
        flush(server);
        return journal.getGameModeEntry(player.getUUID()).isEmpty();
    }

    public static boolean markGameModeRestorePending(MinecraftServer server, UUID playerId) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(playerId, "playerId");
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        RecoveryJournalData.GameModeEntry entry = journal.getGameModeEntry(playerId).orElse(null);
        if (entry == null || entry.conflict()) {
            return false;
        }
        if (journal.markGameModePending(playerId)) {
            flush(server);
        }
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        return player != null && restoreGameMode(player);
    }

    public static boolean undoBlockMutation(ServerPlayer actor, UUID entryId) {
        requireAdministrator(actor);
        Objects.requireNonNull(entryId, "entryId");
        MinecraftServer server = actor.serverLevel().getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        RecoveryJournalData.BlockMutationEntry entry = journal.getBlockEntry(entryId).orElse(null);
        if (entry == null || entry.conflict()) {
            return false;
        }

        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, entry.dimension()));
        if (level == null || !level.hasChunkAt(entry.position())) {
            return false;
        }

        try {
            BlockState original = NbtUtils.readBlockState(
                    blockLookup(level.registryAccess()),
                    entry.originalState()
            );
            BlockState applied = NbtUtils.readBlockState(
                    blockLookup(level.registryAccess()),
                    entry.appliedState()
            );
            BlockState current = level.getBlockState(entry.position());
            if (current.equals(applied)) {
                if (!level.setBlock(entry.position(), original, 3)) {
                    return false;
                }
            } else if (!current.equals(original)) {
                journal.markBlockConflict(entryId);
                flush(server);
                return false;
            }
            journal.removeBlockEntry(entryId);
            flush(server);
            return true;
        } catch (RuntimeException exception) {
            journal.markBlockConflict(entryId);
            flush(server);
            LOGGER.error("Selective Undo refused an unsafe world mutation {}.", entryId, exception);
            return false;
        }
    }

    public static List<RecoveryJournalData.BlockMutationEntry> listBlockMutations(ServerPlayer actor) {
        requireAdministrator(actor);
        return List.copyOf(RecoveryJournalData.get(actor.serverLevel().getServer()).blockEntries());
    }

    public static List<RecoveryJournalData.GameModeEntry> listGameModeMutations(ServerPlayer actor) {
        requireAdministrator(actor);
        return List.copyOf(RecoveryJournalData.get(actor.serverLevel().getServer()).gameModeEntries());
    }

    public static boolean resolveGameModeConflict(
            ServerPlayer actor,
            ServerPlayer target,
            boolean forceRestoreOriginal
    ) {
        Objects.requireNonNull(target, "target");
        MinecraftServer server = actor.serverLevel().getServer();
        if (target.serverLevel().getServer() != server) {
            throw new IllegalArgumentException("The target player must belong to the administrator's server.");
        }
        return resolveGameModeConflict(actor, target.getUUID(), forceRestoreOriginal);
    }

    /**
     * Resolves a conflict by UUID. Preserving an external change is allowed while the player is offline;
     * restoring the original GameMode requires the player to be online.
     */
    public static boolean resolveGameModeConflict(
            ServerPlayer actor,
            UUID playerId,
            boolean forceRestoreOriginal
    ) {
        requireAdministrator(actor);
        Objects.requireNonNull(playerId, "playerId");
        MinecraftServer server = actor.serverLevel().getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        RecoveryJournalData.GameModeEntry entry = journal.getGameModeEntry(playerId).orElse(null);
        if (entry == null || !entry.conflict()) {
            return false;
        }
        if (forceRestoreOriginal) {
            ServerPlayer target = server.getPlayerList().getPlayer(playerId);
            if (target == null) {
                return false;
            }
            if (target.gameMode.getGameModeForPlayer() != entry.original()
                    && !target.setGameMode(entry.original())) {
                return false;
            }
        }
        journal.removeGameModeEntry(playerId);
        flush(server);
        return true;
    }

    public static boolean resolveBlockConflict(
            ServerPlayer actor,
            UUID entryId,
            boolean forceRestoreOriginal
    ) {
        requireAdministrator(actor);
        Objects.requireNonNull(entryId, "entryId");
        MinecraftServer server = actor.serverLevel().getServer();
        RecoveryJournalData journal = RecoveryJournalData.get(server);
        RecoveryJournalData.BlockMutationEntry entry = journal.getBlockEntry(entryId).orElse(null);
        if (entry == null || !entry.conflict()) {
            return false;
        }
        if (forceRestoreOriginal) {
            try {
                ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, entry.dimension()));
                if (level == null || !level.hasChunkAt(entry.position())) {
                    return false;
                }
                BlockState original = NbtUtils.readBlockState(
                        blockLookup(level.registryAccess()),
                        entry.originalState()
                );
                if (!level.getBlockState(entry.position()).equals(original)
                        && !level.setBlock(entry.position(), original, 3)) {
                    return false;
                }
            } catch (RuntimeException exception) {
                LOGGER.error("Recovery Review refused an unsafe conflict resolution for block entry {}.", entryId, exception);
                return false;
            }
        }
        journal.removeBlockEntry(entryId);
        flush(server);
        return true;
    }

    private static void recoverGameMode(
            ServerPlayer player,
            RecoveryJournalData journal,
            RecoveryJournalData.GameModeEntry entry
    ) {
        if (entry.conflict()) {
            return;
        }
        GameType current = player.gameMode.getGameModeForPlayer();
        GameModeRecoveryPolicy.Decision decision = GameModeRecoveryPolicy.evaluate(current, entry);
        switch (decision) {
            case RESTORE_ORIGINAL -> {
                if (player.setGameMode(entry.original())) {
                    journal.removeGameModeEntry(entry.playerId());
                } else {
                    journal.markGameModeConflict(entry.playerId());
                }
            }
            case CLEAR_ALREADY_RESTORED -> journal.removeGameModeEntry(entry.playerId());
            case PRESERVE_EXTERNAL_CHANGE -> {
                journal.markGameModeConflict(entry.playerId());
                LOGGER.warn(
                        "GameMode recovery conflict for player {}: expected {}, found {}. Preserving administrator change.",
                        entry.playerId(),
                        entry.applied(),
                        current
                );
            }
        }
    }

    private static void recoverBlock(
            ServerLevel level,
            RecoveryJournalData journal,
            RecoveryJournalData.BlockMutationEntry entry
    ) {
        if (entry.conflict()) {
            return;
        }
        try {
            BlockState original = NbtUtils.readBlockState(
                    blockLookup(level.registryAccess()),
                    entry.originalState()
            );
            BlockState applied = NbtUtils.readBlockState(
                    blockLookup(level.registryAccess()),
                    entry.appliedState()
            );
            BlockState current = level.getBlockState(entry.position());
            if (current.equals(applied)) {
                if (level.setBlock(entry.position(), original, 3)) {
                    journal.removeBlockEntry(entry.id());
                } else {
                    journal.markBlockConflict(entry.id());
                }
            } else if (current.equals(original)) {
                journal.removeBlockEntry(entry.id());
            } else {
                journal.markBlockConflict(entry.id());
                LOGGER.warn(
                        "World recovery conflict at {} {}: current block differs from both journal states; preserving it.",
                        entry.dimension(),
                        entry.position()
                );
            }
        } catch (RuntimeException exception) {
            journal.markBlockConflict(entry.id());
            LOGGER.error("Unable to recover world mutation {} safely.", entry.id(), exception);
        }
    }

    private static HolderGetter<Block> blockLookup(RegistryAccess registryAccess) {
        return registryAccess.asGetterLookup().lookupOrThrow(Registries.BLOCK);
    }

    private static void requireAdministrator(ServerPlayer actor) {
        Objects.requireNonNull(actor, "actor");
        if (actor.level().isClientSide || !AdminPermissionPolicy.isAuthorized(
                actor.hasPermissions(AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL)
                        ? AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL
                        : 0
        )) {
            throw new SecurityException("Recovery conflict resolution requires permission level 4.");
        }
    }

    private static void flush(MinecraftServer server) {
        server.overworld().getDataStorage().save();
    }

    public record BlockMutationRequest(BlockPos position, BlockState appliedState) {
        public BlockMutationRequest {
            position = Objects.requireNonNull(position, "position").immutable();
            Objects.requireNonNull(appliedState, "appliedState");
        }
    }

    private record PreparedBlockMutation(
            UUID id,
            BlockPos position,
            BlockState originalState,
            BlockState appliedState
    ) {
    }
}
