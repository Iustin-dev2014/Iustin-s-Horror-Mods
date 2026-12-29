package com.iustin.thewatcher.persistence;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

public final class PlayerFearData extends SavedData {
    public static final String DATA_NAME = "the_watcher_player_fear";
    private static final String SCHEMA_VERSION_KEY = "schema_version";
    private static final String PLAYERS_KEY = "players";
    private static final String PLAYER_UUID_KEY = "player_uuid";
    private static final String FEAR_KEY = "fear";
    private static final int CURRENT_SCHEMA_VERSION = 1;
    private static final int MAX_SUPPORTED_FEAR = 1000;
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Map<UUID, Integer> fearByPlayer = new HashMap<>();

    public static PlayerFearData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return server.overworld().getDataStorage().computeIfAbsent(
                PlayerFearData::load,
                PlayerFearData::new,
                DATA_NAME
        );
    }

    public static PlayerFearData load(CompoundTag tag) {
        Objects.requireNonNull(tag, "tag");
        int schemaVersion = tag.getInt(SCHEMA_VERSION_KEY);
        if (schemaVersion > CURRENT_SCHEMA_VERSION) {
            throw new IllegalStateException(
                    "The Watcher player Fear schema " + schemaVersion
                            + " is newer than supported schema " + CURRENT_SCHEMA_VERSION
            );
        }

        PlayerFearData data = new PlayerFearData();
        ListTag players = tag.getList(PLAYERS_KEY, Tag.TAG_COMPOUND);
        for (int index = 0; index < players.size(); index++) {
            CompoundTag playerTag = players.getCompound(index);
            if (!playerTag.contains(PLAYER_UUID_KEY, Tag.TAG_INT_ARRAY)
                    || !playerTag.contains(FEAR_KEY, Tag.TAG_INT)) {
                LOGGER.warn("Skipping malformed player Fear record at index {}.", index);
                continue;
            }

            UUID playerId;
            try {
                playerId = playerTag.getUUID(PLAYER_UUID_KEY);
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Skipping player Fear record with malformed UUID at index {}.", index, exception);
                continue;
            }

            int storedFear = playerTag.getInt(FEAR_KEY);
            int boundedFear = Math.max(0, Math.min(MAX_SUPPORTED_FEAR, storedFear));
            if (boundedFear != storedFear) {
                LOGGER.warn(
                        "Clamped out-of-range persisted Fear value {} for player {} to {}.",
                        storedFear,
                        playerId,
                        boundedFear
                );
            }
            if (data.fearByPlayer.putIfAbsent(playerId, boundedFear) != null) {
                LOGGER.warn("Ignoring duplicate player Fear record for UUID {}.", playerId);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt(SCHEMA_VERSION_KEY, CURRENT_SCHEMA_VERSION);
        ListTag players = new ListTag();
        fearByPlayer.forEach((playerId, fear) -> {
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID(PLAYER_UUID_KEY, playerId);
            playerTag.putInt(FEAR_KEY, fear);
            players.add(playerTag);
        });
        tag.put(PLAYERS_KEY, players);
        return tag;
    }

    public int getFearValue(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return fearByPlayer.getOrDefault(playerId, 0);
    }

    public void setFearValue(UUID playerId, int fearValue) {
        Objects.requireNonNull(playerId, "playerId");
        int boundedFear = Math.max(0, Math.min(MAX_SUPPORTED_FEAR, fearValue));
        int currentFear = getFearValue(playerId);
        if (currentFear == boundedFear) {
            return;
        }

        if (boundedFear == 0) {
            fearByPlayer.remove(playerId);
        } else {
            fearByPlayer.put(playerId, boundedFear);
        }
        setDirty();
    }

    public Map<UUID, Integer> snapshot() {
        return Map.copyOf(fearByPlayer);
    }
}
