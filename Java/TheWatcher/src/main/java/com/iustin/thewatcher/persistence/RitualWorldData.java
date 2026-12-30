package com.iustin.thewatcher.persistence;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

public final class RitualWorldData extends SavedData {
    public static final String DATA_NAME = "the_watcher_ritual_state";
    private static final int SCHEMA_VERSION = 1;
    private static final Logger LOGGER = LogUtils.getLogger();

    private long banishmentUntilGameTime;
    private RitualSession activeSession;

    public static RitualWorldData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return server.overworld().getDataStorage().computeIfAbsent(
                RitualWorldData::load,
                RitualWorldData::new,
                DATA_NAME
        );
    }

    public static RitualWorldData load(CompoundTag tag) {
        Objects.requireNonNull(tag, "tag");
        int schema = tag.getInt("schema_version");
        if (schema > SCHEMA_VERSION) {
            throw new IllegalStateException("The Watcher ritual data schema is newer than this mod.");
        }

        RitualWorldData data = new RitualWorldData();
        data.banishmentUntilGameTime = Math.max(0L, tag.getLong("banishment_until"));
        if (tag.contains("active_session", Tag.TAG_COMPOUND)) {
            CompoundTag sessionTag = tag.getCompound("active_session");
            try {
                ResourceLocation dimension = ResourceLocation.tryParse(sessionTag.getString("dimension"));
                if (dimension == null
                        || !sessionTag.contains("channeler", Tag.TAG_INT_ARRAY)
                        || !sessionTag.contains("altar", Tag.TAG_LONG)) {
                    throw new IllegalArgumentException("Missing ritual session identity.");
                }
                UUID channeler = sessionTag.getUUID("channeler");
                BlockPos altar = BlockPos.of(sessionTag.getLong("altar"));
                int progress = Math.max(0, Math.min(12000, sessionTag.getInt("progress")));
                long nextInterruption = Math.max(0L, sessionTag.getLong("next_interruption"));
                data.activeSession = new RitualSession(
                        dimension,
                        altar,
                        channeler,
                        progress,
                        nextInterruption
                );
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Discarding malformed persisted The Watcher ritual session.", exception);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("schema_version", SCHEMA_VERSION);
        tag.putLong("banishment_until", banishmentUntilGameTime);
        if (activeSession != null) {
            CompoundTag sessionTag = new CompoundTag();
            sessionTag.putString("dimension", activeSession.dimension().toString());
            sessionTag.putUUID("channeler", activeSession.channeler());
            sessionTag.putLong("altar", activeSession.altar().asLong());
            sessionTag.putInt("progress", activeSession.progress());
            sessionTag.putLong("next_interruption", activeSession.nextInterruptionGameTime());
            tag.put("active_session", sessionTag);
        } else {
            tag.remove("active_session");
        }
        return tag;
    }

    public Optional<RitualSession> getActiveSession() {
        return Optional.ofNullable(activeSession);
    }

    public void begin(RitualSession session) {
        Objects.requireNonNull(session, "session");
        if (activeSession != null) {
            throw new IllegalStateException("A world-wide ritual session is already active.");
        }
        activeSession = session;
        setDirty();
    }

    public void updateProgress(int progress, long nextInterruptionGameTime) {
        if (activeSession == null) {
            return;
        }
        if (progress < 0 || progress > 12000 || nextInterruptionGameTime < 0L) {
            throw new IllegalArgumentException("Invalid persisted ritual progress.");
        }
        boolean interruptionDeadlineChanged =
                activeSession.nextInterruptionGameTime() != nextInterruptionGameTime;
        activeSession = activeSession.withProgress(progress, nextInterruptionGameTime);
        if (progress % 20 == 0 || interruptionDeadlineChanged) {
            setDirty();
        }
    }

    public boolean cancel(UUID channeler) {
        Objects.requireNonNull(channeler, "channeler");
        if (activeSession == null || !activeSession.channeler().equals(channeler)) {
            return false;
        }
        activeSession = null;
        setDirty();
        return true;
    }

    public void completeBanishment(long banishmentUntil) {
        if (banishmentUntil < 0L) {
            throw new IllegalArgumentException("Banishment deadline must not be negative.");
        }
        activeSession = null;
        banishmentUntilGameTime = Math.max(banishmentUntilGameTime, banishmentUntil);
        setDirty();
    }

    public boolean isBanished(long overworldGameTime) {
        return overworldGameTime < banishmentUntilGameTime;
    }

    public long banishmentUntilGameTime() {
        return banishmentUntilGameTime;
    }

    public record RitualSession(
            ResourceLocation dimension,
            BlockPos altar,
            UUID channeler,
            int progress,
            long nextInterruptionGameTime
    ) {
        public RitualSession {
            Objects.requireNonNull(dimension, "dimension");
            altar = Objects.requireNonNull(altar, "altar").immutable();
            Objects.requireNonNull(channeler, "channeler");
            if (progress < 0 || progress > 12000 || nextInterruptionGameTime < 0L) {
                throw new IllegalArgumentException("Invalid ritual session values.");
            }
        }

        public RitualSession withProgress(int newProgress, long newNextInterruptionGameTime) {
            return new RitualSession(
                    dimension,
                    altar,
                    channeler,
                    newProgress,
                    newNextInterruptionGameTime
            );
        }
    }
}
