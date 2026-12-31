package com.iustin.thewatcher.persistence;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RitualWorldDataTest {
    @Test
    void persistsActiveSessionIdentityAndProgress() {
        UUID channeler = UUID.randomUUID();
        UUID watcher = UUID.randomUUID();
        RitualWorldData data = new RitualWorldData();
        RitualWorldData.RitualSession session = new RitualWorldData.RitualSession(
                ResourceLocation.tryBuild("minecraft", "overworld"),
                new BlockPos(12, 64, -4),
                channeler,
                watcher,
                240,
                900L
        );

        data.begin(session);
        CompoundTag saved = data.save(new CompoundTag());
        RitualWorldData restored = RitualWorldData.load(saved);

        assertEquals(session, restored.getActiveSession().orElseThrow());
    }

    @Test
    void persistsUuidBoundTemporaryBanishment() {
        UUID watcher = UUID.randomUUID();
        UUID differentWatcher = UUID.randomUUID();
        RitualWorldData data = new RitualWorldData();
        data.completeBanishment(watcher, 5000L);

        RitualWorldData restored = RitualWorldData.load(data.save(new CompoundTag()));

        assertTrue(restored.isBanished(4999L));
        assertTrue(restored.isBanished(watcher, 4999L));
        assertFalse(restored.isBanished(differentWatcher, 4999L));
        assertFalse(restored.isBanished(watcher, 5000L));
    }
}
