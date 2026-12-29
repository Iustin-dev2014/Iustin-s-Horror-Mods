package com.iustin.thewatcher.config;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public final class WatcherConfig {
    public static final Server SERVER;
    public static final ForgeConfigSpec SERVER_SPEC;

    static {
        Pair<Server, ForgeConfigSpec> pair =
                new ForgeConfigSpec.Builder().configure(Server::new);
        SERVER = pair.getLeft();
        SERVER_SPEC = pair.getRight();
    }

    private WatcherConfig() {
        throw new IllegalStateException("Utility class");
    }

    public static final class Server {
        public final ForgeConfigSpec.BooleanValue enabled;
        public final ForgeConfigSpec.BooleanValue allowCreativeSpawn;
        public final ForgeConfigSpec.BooleanValue naturalSpawnEnabled;
        public final ForgeConfigSpec.IntValue spawnIntervalTicks;
        public final ForgeConfigSpec.IntValue maximumFear;
        public final ForgeConfigSpec.IntValue maximumWorldChangesPerEvent;
        public final ForgeConfigSpec.BooleanValue memorySensorsEnabled;
        public final ForgeConfigSpec.IntValue memoryRetentionDays;
        public final ForgeConfigSpec.IntValue maximumObservationsPerPlayer;
        public final ForgeConfigSpec.IntValue auditRetentionDays;
        public final ForgeConfigSpec.IntValue historyRetentionDays;

        private Server(ForgeConfigSpec.Builder builder) {
            builder.push("general");
            enabled = builder.comment("Enable The Watcher gameplay systems. Disabling restores safely recoverable owned mutations.")
                    .define("enabled", true);
            builder.pop();

            builder.push("spawn");
            allowCreativeSpawn = builder.comment("Allow natural Watcher spawning while the target player is in Creative.")
                    .define("allowCreativeSpawn", false);
            naturalSpawnEnabled = builder.comment("Enable natural encounters; admin spawn is independent.")
                    .define("naturalSpawnEnabled", true);
            spawnIntervalTicks = builder.comment("Encounter director evaluation interval in ticks.")
                    .defineInRange("spawnIntervalTicks", 1200, 20, 120000);
            builder.pop();

            builder.push("fear");
            maximumFear = builder.comment("Maximum per-player Fear value.")
                    .defineInRange("maximumFear", 100, 1, 1000);
            builder.pop();

            builder.push("worldManipulation");
            maximumWorldChangesPerEvent = builder.comment("Maximum world mutations performed by one event.")
                    .defineInRange("maximumChangesPerEvent", 32, 0, 4096);
            builder.pop();

            builder.push("memory");
            memorySensorsEnabled = builder.comment("Enable automatic server-side player behavior observation.")
                    .define("sensorsEnabled", true);
            builder.pop();

            builder.push("retention");
            memoryRetentionDays = builder.comment("Retention for player behavior memory.")
                    .defineInRange("memoryDays", 90, 1, 36500);
            maximumObservationsPerPlayer = builder.comment("Maximum behavior memory observations retained per player.")
                    .defineInRange("maximumObservationsPerPlayer", 512, 16, 4096);
            auditRetentionDays = builder.comment("Retention for administrator audit records.")
                    .defineInRange("auditDays", 180, 1, 36500);
            historyRetentionDays = builder.comment("Retention for encounter and world history.")
                    .defineInRange("historyDays", 180, 1, 36500);
            builder.pop();
        }
    }
}
