package com.iustin.thewatcher.persistence;

import com.iustin.thewatcher.memory.ObservationType;
import com.iustin.thewatcher.memory.PlayerMemoryObservation;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerMemoryDataTest {
    private static final ResourceLocation OVERWORLD = ResourceLocation.tryBuild("minecraft", "overworld");

    @Test
    void persistsObservationsPerPlayer() {
        PlayerMemoryData original = new PlayerMemoryData();
        UUID firstPlayer = UUID.randomUUID();
        UUID secondPlayer = UUID.randomUUID();
        PlayerMemoryObservation observation = observation(ObservationType.BASE_LOCATION, 120L);

        original.record(firstPlayer, observation, 32);
        original.record(secondPlayer, observation(ObservationType.SLEEPING_LOCATION, 240L), 32);

        PlayerMemoryData restored = PlayerMemoryData.load(original.save(new CompoundTag()));

        assertEquals(List.of(observation), restored.getObservations(firstPlayer));
        assertEquals(1, restored.getObservations(secondPlayer).size());
        assertEquals(2, restored.snapshot().size());
    }

    @Test
    void enforcesPerPlayerBoundByDroppingOldestObservation() {
        PlayerMemoryData data = new PlayerMemoryData();
        UUID playerId = UUID.randomUUID();

        data.record(playerId, observation(ObservationType.PLAYER_ACTION, 1L), 2);
        data.record(playerId, observation(ObservationType.ROUTE_POINT, 2L), 2);
        data.record(playerId, observation(ObservationType.FREQUENT_AREA, 3L), 2);

        List<PlayerMemoryObservation> observations = data.getObservations(playerId);
        assertEquals(2, observations.size());
        assertEquals(2L, observations.get(0).gameTime());
        assertEquals(3L, observations.get(1).gameTime());
    }

    @Test
    void prunesOnlyExpiredRecordsAndPreservesFutureGameTimeRecords() {
        PlayerMemoryData data = new PlayerMemoryData();
        UUID playerId = UUID.randomUUID();
        data.record(playerId, observation(ObservationType.PLAYER_ACTION, 10L), 32);
        data.record(playerId, observation(ObservationType.BASE_LOCATION, 50L), 32);
        data.record(playerId, observation(ObservationType.ROUTE_POINT, 150L), 32);

        assertEquals(1, data.pruneExpired(100L, 50L));
        List<PlayerMemoryObservation> remaining = data.getObservations(playerId);
        assertEquals(2, remaining.size());
        assertEquals(50L, remaining.get(0).gameTime());
        assertEquals(150L, remaining.get(1).gameTime());
    }

    @Test
    void returnsOnlyMostRecentObservationsInChronologicalOrder() {
        PlayerMemoryData data = new PlayerMemoryData();
        UUID playerId = UUID.randomUUID();
        data.record(playerId, observation(ObservationType.PLAYER_ACTION, 1L), 32);
        data.record(playerId, observation(ObservationType.ROUTE_POINT, 2L), 32);
        data.record(playerId, observation(ObservationType.HIDING_LOCATION, 3L), 32);

        List<PlayerMemoryObservation> recent = data.getRecentObservations(playerId, 2);

        assertEquals(2, recent.size());
        assertEquals(2L, recent.get(0).gameTime());
        assertEquals(3L, recent.get(1).gameTime());
    }

    @Test
    void rejectsNegativeTimeAndBoundsDetail() {
        assertThrows(IllegalArgumentException.class, () -> observation(ObservationType.PLAYER_ACTION, -1L));
        String longDetail = "x".repeat(200);
        PlayerMemoryObservation bounded = new PlayerMemoryObservation(
                ObservationType.PLAYER_ACTION,
                OVERWORLD,
                new BlockPos(0, 64, 0),
                0L,
                longDetail
        );
        assertEquals(PlayerMemoryObservation.MAX_DETAIL_LENGTH, bounded.detail().length());
    }

    @Test
    void malformedObservationsAreSkippedDuringLoad() {
        CompoundTag root = new CompoundTag();
        root.putInt("schema_version", 1);
        ListTag players = new ListTag();
        CompoundTag player = new CompoundTag();
        player.putUUID("player_uuid", UUID.randomUUID());
        ListTag observations = new ListTag();
        CompoundTag malformed = new CompoundTag();
        malformed.putString("type", "NOT_A_REAL_TYPE");
        malformed.putString("dimension", "minecraft:overworld");
        malformed.putInt("x", 0);
        malformed.putInt("y", 64);
        malformed.putInt("z", 0);
        malformed.putLong("game_time", 1L);
        observations.add(malformed);
        player.put("observations", observations);
        players.add(player);
        root.put("players", players);

        PlayerMemoryData restored = PlayerMemoryData.load(root);

        assertTrue(restored.snapshot().isEmpty());
    }

    private static PlayerMemoryObservation observation(ObservationType type, long gameTime) {
        return new PlayerMemoryObservation(
                type,
                OVERWORLD,
                new BlockPos(10, 64, 20),
                gameTime,
                "test"
        );
    }
}
