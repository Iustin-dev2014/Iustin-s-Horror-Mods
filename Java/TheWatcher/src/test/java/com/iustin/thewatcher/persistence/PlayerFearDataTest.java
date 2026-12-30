package com.iustin.thewatcher.persistence;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerFearDataTest {
    @Test
    void persistsFearByPlayerUuid() {
        PlayerFearData original = new PlayerFearData();
        UUID playerId = UUID.randomUUID();
        original.setFearValue(playerId, 73);

        PlayerFearData restored = PlayerFearData.load(original.save(new CompoundTag()));

        assertEquals(73, restored.getFearValue(playerId));
        assertEquals(1, restored.snapshot().size());
    }

    @Test
    void clampsStoredValuesAndRemovesZeroEntries() {
        PlayerFearData data = new PlayerFearData();
        UUID playerId = UUID.randomUUID();

        data.setFearValue(playerId, 5000);
        assertEquals(1000, data.getFearValue(playerId));

        data.setFearValue(playerId, 0);
        assertEquals(0, data.getFearValue(playerId));
        assertTrue(data.snapshot().isEmpty());
    }

    @Test
    void missingPlayerDefaultsToZero() {
        PlayerFearData data = new PlayerFearData();

        assertEquals(0, data.getFearValue(UUID.randomUUID()));
    }

    @Test
    void malformedRecordsAreIgnored() {
        CompoundTag root = new CompoundTag();
        root.putInt("schema_version", 1);
        ListTag players = new ListTag();
        CompoundTag malformed = new CompoundTag();
        malformed.putString("player_uuid", "invalid");
        malformed.putInt("fear", 42);
        players.add(malformed);
        root.put("players", players);

        PlayerFearData restored = PlayerFearData.load(root);

        assertTrue(restored.snapshot().isEmpty());
        assertFalse(restored.isDirty());
    }
}
