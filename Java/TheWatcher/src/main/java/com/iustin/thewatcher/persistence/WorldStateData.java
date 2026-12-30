package com.iustin.thewatcher.persistence;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

public final class WorldStateData extends SavedData {
    public static final String DATA_NAME = "the_watcher_world";
    private static final String SCHEMA_VERSION_KEY = "schema_version";
    private static final String ACTIVE_WATCHER_KEY = "active_watcher_uuid";
    private static final String ADMINISTRATOR_TARGET_KEY = "administrator_target_uuid";
    private static final int CURRENT_SCHEMA_VERSION = 1;
    private static final Logger LOGGER = LogUtils.getLogger();

    private UUID activeWatcherId;
    private UUID administratorTargetId;

    public static WorldStateData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return server.overworld().getDataStorage().computeIfAbsent(
                WorldStateData::load,
                WorldStateData::new,
                DATA_NAME
        );
    }

    public static WorldStateData load(CompoundTag tag) {
        Objects.requireNonNull(tag, "tag");
        int schemaVersion = tag.getInt(SCHEMA_VERSION_KEY);
        if (schemaVersion > CURRENT_SCHEMA_VERSION) {
            throw new IllegalStateException(
                    "The Watcher world data schema " + schemaVersion
                            + " is newer than supported schema " + CURRENT_SCHEMA_VERSION
            );
        }

        WorldStateData data = new WorldStateData();
        data.activeWatcherId = readUuid(tag, ACTIVE_WATCHER_KEY);
        data.administratorTargetId = readUuid(tag, ADMINISTRATOR_TARGET_KEY);
        return data;
    }

    private static UUID readUuid(CompoundTag tag, String key) {
        if (tag.contains(key, Tag.TAG_INT_ARRAY)) {
            try {
                return tag.getUUID(key);
            } catch (IllegalArgumentException exception) {
                LOGGER.error("Ignoring malformed UUID '{}' in saved world data.", key, exception);
            }
        } else if (tag.contains(key)) {
            LOGGER.error("Ignoring UUID '{}' with unexpected NBT type {}.", key, tag.getTagType(key));
        }
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt(SCHEMA_VERSION_KEY, CURRENT_SCHEMA_VERSION);
        if (activeWatcherId != null) {
            tag.putUUID(ACTIVE_WATCHER_KEY, activeWatcherId);
        }
        if (administratorTargetId != null) {
            tag.putUUID(ADMINISTRATOR_TARGET_KEY, administratorTargetId);
        }
        return tag;
    }

    public Optional<UUID> getActiveWatcherId() {
        return Optional.ofNullable(activeWatcherId);
    }

    public Optional<UUID> getAdministratorTargetId() {
        return Optional.ofNullable(administratorTargetId);
    }

    public void setAdministratorTarget(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        if (!playerId.equals(administratorTargetId)) {
            administratorTargetId = playerId;
            setDirty();
        }
    }

    public void clearAdministratorTarget() {
        if (administratorTargetId != null) {
            administratorTargetId = null;
            setDirty();
        }
    }

    public boolean claimWatcher(UUID watcherId) {
        Objects.requireNonNull(watcherId, "watcherId");
        if (activeWatcherId != null) {
            return activeWatcherId.equals(watcherId);
        }
        activeWatcherId = watcherId;
        setDirty();
        return true;
    }

    public boolean releaseWatcher(UUID watcherId) {
        Objects.requireNonNull(watcherId, "watcherId");
        if (!watcherId.equals(activeWatcherId)) {
            return false;
        }
        activeWatcherId = null;
        setDirty();
        return true;
    }
}
