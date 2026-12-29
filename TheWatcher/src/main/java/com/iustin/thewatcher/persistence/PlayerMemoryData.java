package com.iustin.thewatcher.persistence;

import com.mojang.logging.LogUtils;
import com.iustin.thewatcher.memory.ObservationType;
import com.iustin.thewatcher.memory.PlayerMemoryObservation;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

public final class PlayerMemoryData extends SavedData {
    public static final String DATA_NAME = "the_watcher_player_memory";
    private static final String SCHEMA_VERSION_KEY = "schema_version";
    private static final String PLAYERS_KEY = "players";
    private static final String PLAYER_UUID_KEY = "player_uuid";
    private static final String OBSERVATIONS_KEY = "observations";
    private static final String TYPE_KEY = "type";
    private static final String DIMENSION_KEY = "dimension";
    private static final String X_KEY = "x";
    private static final String Y_KEY = "y";
    private static final String Z_KEY = "z";
    private static final String GAME_TIME_KEY = "game_time";
    private static final String DETAIL_KEY = "detail";
    private static final int CURRENT_SCHEMA_VERSION = 1;
    private static final int MAX_SUPPORTED_OBSERVATIONS_PER_PLAYER = 4096;
    private static final int MAX_SUPPORTED_PLAYERS = 10000;
    private static final int MAX_SUPPORTED_TOTAL_OBSERVATIONS = 250000;
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Map<UUID, Deque<PlayerMemoryObservation>> observationsByPlayer = new HashMap<>();
    private int totalObservationCount;

    public static PlayerMemoryData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return server.overworld().getDataStorage().computeIfAbsent(
                PlayerMemoryData::load,
                PlayerMemoryData::new,
                DATA_NAME
        );
    }

    public static PlayerMemoryData load(CompoundTag tag) {
        Objects.requireNonNull(tag, "tag");
        int schemaVersion = tag.getInt(SCHEMA_VERSION_KEY);
        if (schemaVersion > CURRENT_SCHEMA_VERSION) {
            throw new IllegalStateException(
                    "The Watcher player memory schema " + schemaVersion
                            + " is newer than supported schema " + CURRENT_SCHEMA_VERSION
            );
        }

        PlayerMemoryData data = new PlayerMemoryData();
        ListTag players = tag.getList(PLAYERS_KEY, Tag.TAG_COMPOUND);
        int acceptedPlayers = 0;
        int acceptedObservations = 0;
        for (int playerIndex = 0; playerIndex < players.size(); playerIndex++) {
            if (acceptedObservations >= MAX_SUPPORTED_TOTAL_OBSERVATIONS) {
                LOGGER.warn("Global player memory load limit reached; remaining records are ignored.");
                break;
            }
            CompoundTag playerTag = players.getCompound(playerIndex);
            if (!playerTag.hasUUID(PLAYER_UUID_KEY)) {
                LOGGER.warn("Skipping player memory entry without a valid UUID at index {}.", playerIndex);
                continue;
            }

            UUID playerId = playerTag.getUUID(PLAYER_UUID_KEY);
            if (data.observationsByPlayer.containsKey(playerId)) {
                LOGGER.warn("Ignoring duplicate player memory entry for UUID {}.", playerId);
                continue;
            }
            if (acceptedPlayers >= MAX_SUPPORTED_PLAYERS) {
                LOGGER.warn("Player memory load limit reached; remaining player records are ignored.");
                break;
            }

            Deque<PlayerMemoryObservation> observations = new ArrayDeque<>();
            ListTag storedObservations = playerTag.getList(OBSERVATIONS_KEY, Tag.TAG_COMPOUND);
            int start = Math.max(0, storedObservations.size() - MAX_SUPPORTED_OBSERVATIONS_PER_PLAYER);
            for (int observationIndex = start;
                    observationIndex < storedObservations.size()
                            && acceptedObservations < MAX_SUPPORTED_TOTAL_OBSERVATIONS;
                    observationIndex++) {
                PlayerMemoryObservation observation = readObservation(
                        storedObservations.getCompound(observationIndex),
                        playerId,
                        observationIndex
                );
                if (observation != null) {
                    observations.addLast(observation);
                    acceptedObservations++;
                }
            }
            if (!observations.isEmpty()) {
                data.observationsByPlayer.put(playerId, observations);
                acceptedPlayers++;
            }
        }
        data.totalObservationCount = acceptedObservations;
        return data;
    }

    private static PlayerMemoryObservation readObservation(
            CompoundTag tag,
            UUID playerId,
            int index
    ) {
        if (!tag.contains(TYPE_KEY, Tag.TAG_STRING)
                || !tag.contains(DIMENSION_KEY, Tag.TAG_STRING)
                || !tag.contains(X_KEY, Tag.TAG_INT)
                || !tag.contains(Y_KEY, Tag.TAG_INT)
                || !tag.contains(Z_KEY, Tag.TAG_INT)
                || !tag.contains(GAME_TIME_KEY, Tag.TAG_LONG)) {
            LOGGER.warn("Skipping malformed memory observation {} for player {}.", index, playerId);
            return null;
        }

        try {
            ObservationType type = ObservationType.valueOf(tag.getString(TYPE_KEY));
            ResourceLocation dimension = ResourceLocation.tryParse(tag.getString(DIMENSION_KEY));
            if (dimension == null) {
                LOGGER.warn("Skipping memory observation {} with invalid dimension for player {}.", index, playerId);
                return null;
            }
            String detail = tag.contains(DETAIL_KEY, Tag.TAG_STRING) ? tag.getString(DETAIL_KEY) : "";
            return new PlayerMemoryObservation(
                    type,
                    dimension,
                    new BlockPos(tag.getInt(X_KEY), tag.getInt(Y_KEY), tag.getInt(Z_KEY)),
                    tag.getLong(GAME_TIME_KEY),
                    detail
            );
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("Skipping invalid memory observation {} for player {}.", index, playerId, exception);
            return null;
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt(SCHEMA_VERSION_KEY, CURRENT_SCHEMA_VERSION);
        ListTag players = new ListTag();
        observationsByPlayer.forEach((playerId, observations) -> {
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID(PLAYER_UUID_KEY, playerId);
            ListTag storedObservations = new ListTag();
            observations.forEach(observation -> {
                CompoundTag observationTag = new CompoundTag();
                observationTag.putString(TYPE_KEY, observation.type().name());
                observationTag.putString(DIMENSION_KEY, observation.dimension().toString());
                observationTag.putInt(X_KEY, observation.position().getX());
                observationTag.putInt(Y_KEY, observation.position().getY());
                observationTag.putInt(Z_KEY, observation.position().getZ());
                observationTag.putLong(GAME_TIME_KEY, observation.gameTime());
                observationTag.putString(DETAIL_KEY, observation.detail());
                storedObservations.add(observationTag);
            });
            playerTag.put(OBSERVATIONS_KEY, storedObservations);
            players.add(playerTag);
        });
        tag.put(PLAYERS_KEY, players);
        return tag;
    }

    public void record(
            UUID playerId,
            PlayerMemoryObservation observation,
            int maximumObservations
    ) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(observation, "observation");
        int boundedMaximum = Math.max(1, Math.min(MAX_SUPPORTED_OBSERVATIONS_PER_PLAYER, maximumObservations));
        Deque<PlayerMemoryObservation> observations = observationsByPlayer.get(playerId);
        if (observations == null) {
            if (observationsByPlayer.size() >= MAX_SUPPORTED_PLAYERS) {
                return;
            }
            observations = new ArrayDeque<>();
            observationsByPlayer.put(playerId, observations);
        }
        if (observation.equals(observations.peekLast())) {
            return;
        }
        if (totalObservationCount >= MAX_SUPPORTED_TOTAL_OBSERVATIONS) {
            evictOldestObservation();
            observations = observationsByPlayer.get(playerId);
            if (observations == null) {
                observations = new ArrayDeque<>();
                observationsByPlayer.put(playerId, observations);
            }
        }
        observations.addLast(observation);
        totalObservationCount++;
        while (observations.size() > boundedMaximum) {
            observations.removeFirst();
            totalObservationCount--;
        }
        setDirty();
    }

    public int pruneExpired(long currentGameTime, long retentionTicks) {
        if (currentGameTime < 0L || retentionTicks < 0L) {
            throw new IllegalArgumentException("Game time and retention must not be negative");
        }
        int removed = 0;
        var playerIterator = observationsByPlayer.entrySet().iterator();
        while (playerIterator.hasNext()) {
            Deque<PlayerMemoryObservation> observations = playerIterator.next().getValue();
            int originalSize = observations.size();
            observations.removeIf(observation ->
                    currentGameTime >= observation.gameTime()
                            && currentGameTime - observation.gameTime() > retentionTicks
            );
            removed += originalSize - observations.size();
            if (observations.isEmpty()) {
                playerIterator.remove();
            }
        }
        if (removed > 0) {
            totalObservationCount -= removed;
            setDirty();
        }
        return removed;
    }

    private void evictOldestObservation() {
        UUID oldestPlayerId = null;
        long oldestGameTime = Long.MAX_VALUE;
        for (Map.Entry<UUID, Deque<PlayerMemoryObservation>> entry : observationsByPlayer.entrySet()) {
            PlayerMemoryObservation first = entry.getValue().peekFirst();
            if (first != null && first.gameTime() < oldestGameTime) {
                oldestGameTime = first.gameTime();
                oldestPlayerId = entry.getKey();
            }
        }
        if (oldestPlayerId == null) {
            totalObservationCount = 0;
            return;
        }
        Deque<PlayerMemoryObservation> oldest = observationsByPlayer.get(oldestPlayerId);
        oldest.removeFirst();
        totalObservationCount--;
        if (oldest.isEmpty()) {
            observationsByPlayer.remove(oldestPlayerId);
        }
    }

    public List<PlayerMemoryObservation> getObservations(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        Deque<PlayerMemoryObservation> observations = observationsByPlayer.get(playerId);
        return observations == null ? List.of() : List.copyOf(new ArrayList<>(observations));
    }

    public List<PlayerMemoryObservation> getRecentObservations(UUID playerId, int maximumResults) {
        Objects.requireNonNull(playerId, "playerId");
        if (maximumResults < 1 || maximumResults > MAX_SUPPORTED_OBSERVATIONS_PER_PLAYER) {
            throw new IllegalArgumentException("maximumResults must be between 1 and "
                    + MAX_SUPPORTED_OBSERVATIONS_PER_PLAYER);
        }
        Deque<PlayerMemoryObservation> observations = observationsByPlayer.get(playerId);
        if (observations == null || observations.isEmpty()) {
            return List.of();
        }

        List<PlayerMemoryObservation> recent = new ArrayList<>(Math.min(maximumResults, observations.size()));
        var iterator = observations.descendingIterator();
        while (iterator.hasNext() && recent.size() < maximumResults) {
            recent.add(iterator.next());
        }
        java.util.Collections.reverse(recent);
        return List.copyOf(recent);
    }

    public Map<UUID, List<PlayerMemoryObservation>> snapshot() {
        Map<UUID, List<PlayerMemoryObservation>> snapshot = new HashMap<>();
        observationsByPlayer.forEach((playerId, observations) ->
                snapshot.put(playerId, List.copyOf(observations))
        );
        return Map.copyOf(snapshot);
    }
}
