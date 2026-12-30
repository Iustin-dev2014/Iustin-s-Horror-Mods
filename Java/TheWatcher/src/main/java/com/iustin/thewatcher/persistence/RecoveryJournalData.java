package com.iustin.thewatcher.persistence;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

/**
 * Durable intent journal for reversible GameMode and block mutations.
 * Entries are flushed before their corresponding world/player mutation is applied.
 */
public final class RecoveryJournalData extends SavedData {
    public static final String DATA_NAME = "the_watcher_recovery_journal";
    private static final String SCHEMA_KEY = "schema_version";
    private static final String GAME_MODES_KEY = "game_modes";
    private static final String BLOCKS_KEY = "block_mutations";
    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_GAME_MODE_ENTRIES = 10000;
    private static final int MAX_BLOCK_ENTRIES = 4096;
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Map<UUID, GameModeEntry> gameModeEntries = new HashMap<>();
    private final Map<UUID, BlockMutationEntry> blockEntries = new HashMap<>();

    public static RecoveryJournalData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return server.overworld().getDataStorage().computeIfAbsent(
                RecoveryJournalData::load,
                RecoveryJournalData::new,
                DATA_NAME
        );
    }

    public static RecoveryJournalData load(CompoundTag tag) {
        Objects.requireNonNull(tag, "tag");
        int schema = tag.getInt(SCHEMA_KEY);
        if (schema > SCHEMA_VERSION) {
            throw new IllegalStateException("The Watcher recovery journal schema is newer than this mod.");
        }

        RecoveryJournalData data = new RecoveryJournalData();
        ListTag modes = tag.getList(GAME_MODES_KEY, Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(modes.size(), MAX_GAME_MODE_ENTRIES); index++) {
            CompoundTag entryTag = modes.getCompound(index);
            try {
                UUID playerId = entryTag.getUUID("player");
                GameType original = GameType.valueOf(entryTag.getString("original"));
                GameType applied = GameType.valueOf(entryTag.getString("applied"));
                boolean conflict = entryTag.getBoolean("conflict");
                boolean recoveryPending = entryTag.getBoolean("recovery_pending");
                data.gameModeEntries.putIfAbsent(
                        playerId,
                        new GameModeEntry(playerId, original, applied, conflict, recoveryPending)
                );
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Skipping malformed GameMode recovery journal entry at index {}.", index, exception);
            }
        }

        ListTag blocks = tag.getList(BLOCKS_KEY, Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(blocks.size(), MAX_BLOCK_ENTRIES); index++) {
            CompoundTag entryTag = blocks.getCompound(index);
            try {
                UUID id = entryTag.getUUID("id");
                ResourceLocation dimension = ResourceLocation.tryParse(entryTag.getString("dimension"));
                if (dimension == null
                        || !entryTag.contains("position", Tag.TAG_COMPOUND)
                        || !entryTag.contains("original", Tag.TAG_COMPOUND)
                        || !entryTag.contains("applied", Tag.TAG_COMPOUND)) {
                    throw new IllegalArgumentException("Missing block recovery fields.");
                }
                BlockMutationEntry entry = new BlockMutationEntry(
                        id,
                        dimension,
                        NbtUtils.readBlockPos(entryTag.getCompound("position")),
                        entryTag.getCompound("original"),
                        entryTag.getCompound("applied"),
                        entryTag.getBoolean("conflict"),
                        entryTag.getBoolean("recovery_pending")
                );
                data.blockEntries.putIfAbsent(id, entry);
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Skipping malformed block recovery journal entry at index {}.", index, exception);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt(SCHEMA_KEY, SCHEMA_VERSION);
        ListTag modes = new ListTag();
        gameModeEntries.values().forEach(entry -> {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID("player", entry.playerId());
            entryTag.putString("original", entry.original().name());
            entryTag.putString("applied", entry.applied().name());
            entryTag.putBoolean("conflict", entry.conflict());
            entryTag.putBoolean("recovery_pending", entry.recoveryPending());
            modes.add(entryTag);
        });
        tag.put(GAME_MODES_KEY, modes);

        ListTag blocks = new ListTag();
        blockEntries.values().forEach(entry -> {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID("id", entry.id());
            entryTag.putString("dimension", entry.dimension().toString());
            entryTag.put("position", NbtUtils.writeBlockPos(entry.position()));
            entryTag.put("original", entry.originalState());
            entryTag.put("applied", entry.appliedState());
            entryTag.putBoolean("conflict", entry.conflict());
            entryTag.putBoolean("recovery_pending", entry.recoveryPending());
            blocks.add(entryTag);
        });
        tag.put(BLOCKS_KEY, blocks);
        return tag;
    }

    public void addGameModeEntry(UUID playerId, GameType original, GameType applied) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(applied, "applied");
        if (gameModeEntries.size() >= MAX_GAME_MODE_ENTRIES && !gameModeEntries.containsKey(playerId)) {
            throw new IllegalStateException("GameMode recovery journal capacity has been reached.");
        }
        if (gameModeEntries.putIfAbsent(
                playerId,
                new GameModeEntry(playerId, original, applied, false, false)
        ) != null) {
            throw new IllegalStateException("A GameMode recovery entry already exists for player " + playerId);
        }
        setDirty();
    }

    public Optional<GameModeEntry> getGameModeEntry(UUID playerId) {
        return Optional.ofNullable(gameModeEntries.get(Objects.requireNonNull(playerId, "playerId")));
    }

    public void removeGameModeEntry(UUID playerId) {
        if (gameModeEntries.remove(Objects.requireNonNull(playerId, "playerId")) != null) {
            setDirty();
        }
    }

    public void markGameModeConflict(UUID playerId) {
        GameModeEntry entry = gameModeEntries.get(Objects.requireNonNull(playerId, "playerId"));
        if (entry != null && !entry.conflict()) {
            gameModeEntries.put(playerId, entry.withConflict(true));
            setDirty();
        }
    }

    public boolean markGameModePending(UUID playerId) {
        GameModeEntry entry = gameModeEntries.get(Objects.requireNonNull(playerId, "playerId"));
        if (entry == null || entry.conflict() || entry.recoveryPending()) {
            return false;
        }
        gameModeEntries.put(playerId, entry.withRecoveryPending(true));
        setDirty();
        return true;
    }

    public List<GameModeEntry> gameModeEntries() {
        return List.copyOf(gameModeEntries.values());
    }

    public void markAllPending() {
        boolean changed = false;
        for (Map.Entry<UUID, GameModeEntry> entry : gameModeEntries.entrySet()) {
            if (!entry.getValue().conflict() && !entry.getValue().recoveryPending()) {
                entry.setValue(entry.getValue().withRecoveryPending(true));
                changed = true;
            }
        }
        for (Map.Entry<UUID, BlockMutationEntry> entry : blockEntries.entrySet()) {
            if (!entry.getValue().conflict() && !entry.getValue().recoveryPending()) {
                entry.setValue(entry.getValue().withRecoveryPending(true));
                changed = true;
            }
        }
        if (changed) {
            setDirty();
        }
    }

    public void addBlockEntry(
            UUID id,
            ResourceLocation dimension,
            BlockPos position,
            CompoundTag originalState,
            CompoundTag appliedState
    ) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(originalState, "originalState");
        Objects.requireNonNull(appliedState, "appliedState");
        if (blockEntries.size() >= MAX_BLOCK_ENTRIES) {
            throw new IllegalStateException("Block recovery journal capacity has been reached.");
        }
        boolean duplicatePosition = blockEntries.values().stream().anyMatch(entry ->
                entry.dimension().equals(dimension) && entry.position().equals(position)
        );
        if (duplicatePosition) {
            throw new IllegalStateException("A block recovery entry already exists at " + dimension + " " + position);
        }
        blockEntries.put(id, new BlockMutationEntry(
                id,
                dimension,
                position,
                originalState,
                appliedState,
                false,
                false
        ));
        setDirty();
    }

    public Optional<BlockMutationEntry> getBlockEntry(UUID id) {
        return Optional.ofNullable(blockEntries.get(Objects.requireNonNull(id, "id")));
    }

    public List<BlockMutationEntry> blockEntries() {
        return List.copyOf(new ArrayList<>(blockEntries.values()));
    }

    public void removeBlockEntry(UUID id) {
        if (blockEntries.remove(Objects.requireNonNull(id, "id")) != null) {
            setDirty();
        }
    }

    public void markBlockConflict(UUID id) {
        BlockMutationEntry entry = blockEntries.get(Objects.requireNonNull(id, "id"));
        if (entry != null && !entry.conflict()) {
            blockEntries.put(id, entry.withConflict(true));
            setDirty();
        }
    }

    public boolean hasPendingEntries() {
        return !gameModeEntries.isEmpty() || !blockEntries.isEmpty();
    }

    public record GameModeEntry(
            UUID playerId,
            GameType original,
            GameType applied,
            boolean conflict,
            boolean recoveryPending
    ) {
        public GameModeEntry {
            Objects.requireNonNull(playerId, "playerId");
            Objects.requireNonNull(original, "original");
            Objects.requireNonNull(applied, "applied");
        }

        public GameModeEntry withConflict(boolean newConflict) {
            return new GameModeEntry(playerId, original, applied, newConflict, recoveryPending);
        }

        public GameModeEntry withRecoveryPending(boolean pending) {
            return new GameModeEntry(playerId, original, applied, conflict, pending);
        }
    }

    public record BlockMutationEntry(
            UUID id,
            ResourceLocation dimension,
            BlockPos position,
            CompoundTag originalState,
            CompoundTag appliedState,
            boolean conflict,
            boolean recoveryPending
    ) {
        public BlockMutationEntry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(dimension, "dimension");
            position = Objects.requireNonNull(position, "position").immutable();
            originalState = Objects.requireNonNull(originalState, "originalState").copy();
            appliedState = Objects.requireNonNull(appliedState, "appliedState").copy();
        }

        @Override
        public CompoundTag originalState() {
            return originalState.copy();
        }

        @Override
        public CompoundTag appliedState() {
            return appliedState.copy();
        }

        public BlockMutationEntry withConflict(boolean newConflict) {
            return new BlockMutationEntry(
                    id,
                    dimension,
                    position,
                    originalState,
                    appliedState,
                    newConflict,
                    recoveryPending
            );
        }

        public BlockMutationEntry withRecoveryPending(boolean pending) {
            return new BlockMutationEntry(
                    id,
                    dimension,
                    position,
                    originalState,
                    appliedState,
                    conflict,
                    pending
            );
        }
    }
}
