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
    private static final int CURRENT_SCHEMA_VERSION = 1;
    private static final Logger LOGGER = LogUtils.getLogger();

    private UUID activeWatcherId;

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
        if (tag.contains(ACTIVE_WATCHER_KEY, Tag.TAG_INT_ARRAY)) {
            try {
                data.activeWatcherId = tag.getUUID(ACTIVE_WATCHER_KEY);
            } catch (IllegalArgumentException exception) {
                LOGGER.error("Ignoring malformed active Watcher UUID in saved world data.", exception);
            }
        } else if (tag.contains(ACTIVE_WATCHER_KEY)) {
            LOGGER.error(
                    "Ignoring active Watcher UUID with unexpected NBT type {}.",
                    tag.getTagType(ACTIVE_WATCHER_KEY)
            );
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt(SCHEMA_VERSION_KEY, CURRENT_SCHEMA_VERSION);
        if (activeWatcherId != null) {
            tag.putUUID(ACTIVE_WATCHER_KEY, activeWatcherId);
        }
        return tag;
    }

    public Optional<UUID> getActiveWatcherId() {
        return Optional.ofNullable(activeWatcherId);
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
