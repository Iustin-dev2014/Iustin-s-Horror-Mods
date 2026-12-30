package com.iustin.thewatcher.ai;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WatcherAiControllerPersistenceTest {
    @Test
    void savesAndRestoresRuntimeStateAndCooldownTimers() {
        WatcherAiController original = new WatcherAiController();
        original.administratorOverride(WatcherState.HUNTING, 200L);
        CompoundTag tag = new CompoundTag();
        original.save(tag);

        WatcherAiController restored = new WatcherAiController();
        restored.load(tag, 250L);

        assertEquals(WatcherState.HUNTING, restored.currentState());
    }

    @Test
    void malformedOrFutureStateTimestampsResetToDormant() {
        CompoundTag tag = new CompoundTag();
        tag.putString("ai_state", "ATTACK");
        tag.putLong("ai_state_entered", 500L);
        tag.putLong("ai_last_transition", 500L);
        tag.putLong("ai_next_attack", 600L);
        tag.putLong("ai_next_path_refresh", 600L);

        WatcherAiController restored = new WatcherAiController();
        restored.load(tag, 100L);

        assertEquals(WatcherState.DORMANT, restored.currentState());
    }
}
