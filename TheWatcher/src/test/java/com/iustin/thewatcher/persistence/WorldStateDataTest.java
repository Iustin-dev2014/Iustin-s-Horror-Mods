package com.iustin.thewatcher.persistence;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldStateDataTest {
    @Test
    void claimsOnlyOneCanonicalWatcher() {
        WorldStateData data = new WorldStateData();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertTrue(data.claimWatcher(first));
        assertTrue(data.claimWatcher(first));
        assertFalse(data.claimWatcher(second));
        assertEquals(first, data.getActiveWatcherId().orElseThrow());
    }

    @Test
    void onlyCanonicalWatcherCanReleaseLease() {
        WorldStateData data = new WorldStateData();
        UUID canonical = UUID.randomUUID();

        assertTrue(data.claimWatcher(canonical));
        assertFalse(data.releaseWatcher(UUID.randomUUID()));
        assertEquals(canonical, data.getActiveWatcherId().orElseThrow());
        assertTrue(data.releaseWatcher(canonical));
        assertTrue(data.getActiveWatcherId().isEmpty());
    }

    @Test
    void persistsAndRestoresCanonicalWatcher() {
        WorldStateData original = new WorldStateData();
        UUID canonical = UUID.randomUUID();
        original.claimWatcher(canonical);

        WorldStateData restored = WorldStateData.load(original.save(new CompoundTag()));

        assertEquals(canonical, restored.getActiveWatcherId().orElseThrow());
        assertFalse(restored.claimWatcher(UUID.randomUUID()));
    }

    @Test
    void persistsAdministratorTargetAcrossReloads() {
        WorldStateData original = new WorldStateData();
        UUID target = UUID.randomUUID();
        original.setAdministratorTarget(target);

        WorldStateData restored = WorldStateData.load(original.save(new CompoundTag()));

        assertEquals(target, restored.getAdministratorTargetId().orElseThrow());
        restored.clearAdministratorTarget();
        assertTrue(restored.getAdministratorTargetId().isEmpty());
    }

    @Test
    void malformedUuidDoesNotCrashWorldDataLoading() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("schema_version", 1);
        tag.putString("active_watcher_uuid", "not-a-uuid");

        WorldStateData restored = WorldStateData.load(tag);

        assertTrue(restored.getActiveWatcherId().isEmpty());
    }
}
