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
        public final ForgeConfigSpec.IntValue fearGainPerSecond;
        public final ForgeConfigSpec.IntValue fearSightBonus;
        public final ForgeConfigSpec.IntValue fearHuntBonus;
        public final ForgeConfigSpec.IntValue fearDecayIntervalTicks;
        public final ForgeConfigSpec.IntValue fearHudThreshold;
        public final ForgeConfigSpec.IntValue fearProximityRadius;
        public final ForgeConfigSpec.BooleanValue fearHudEnabled;
        public final ForgeConfigSpec.BooleanValue hallucinationsEnabled;
        public final ForgeConfigSpec.IntValue hallucinationMinimumFear;
        public final ForgeConfigSpec.IntValue hallucinationIntervalTicks;
        public final ForgeConfigSpec.IntValue hallucinationRadius;
        public final ForgeConfigSpec.BooleanValue audioEffectsEnabled;
        public final ForgeConfigSpec.BooleanValue cameraEffectsEnabled;
        public final ForgeConfigSpec.BooleanValue ritualsEnabled;
        public final ForgeConfigSpec.IntValue ritualRequiredTicks;
        public final ForgeConfigSpec.IntValue ritualInterruptionRadius;
        public final ForgeConfigSpec.IntValue ritualInterruptionPenaltyPercent;
        public final ForgeConfigSpec.IntValue ritualInterruptionCooldownTicks;
        public final ForgeConfigSpec.IntValue ritualBanishmentTicks;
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
            fearGainPerSecond = builder.comment("Fear gained each second while the Watcher is within the configured proximity radius.")
                    .defineInRange("gainPerSecond", 1, 0, 100);
            fearSightBonus = builder.comment("Additional Fear gained each second while the player has line of sight to the Watcher.")
                    .defineInRange("sightBonus", 1, 0, 100);
            fearHuntBonus = builder.comment("Additional Fear gained each second while the Watcher is Hunting or Attacking.")
                    .defineInRange("huntBonus", 2, 0, 100);
            fearDecayIntervalTicks = builder.comment("Ticks between one-point Fear decay steps while the Watcher is not nearby.")
                    .defineInRange("decayIntervalTicks", 100, 20, 12000);
            fearHudThreshold = builder.comment("Minimum Fear value required before the nearby Watcher HUD is shown.")
                    .defineInRange("hudThreshold", 1, 0, 1000);
            fearProximityRadius = builder.comment("Radius in blocks used for Fear progression and HUD proximity.")
                    .defineInRange("proximityRadius", 32, 4, 128);
            fearHudEnabled = builder.comment("Show the Fear HUD only while the Watcher is nearby and the threshold is met.")
                    .define("hudEnabled", true);
            builder.pop();

            builder.push("hallucinations");
            hallucinationsEnabled = builder.comment("Enable private client-side hallucination events.")
                    .define("enabled", true);
            hallucinationMinimumFear = builder.comment("Minimum Fear required before hallucinations may occur.")
                    .defineInRange("minimumFear", 20, 0, 1000);
            hallucinationIntervalTicks = builder.comment("Minimum evaluation interval between hallucination attempts for one player.")
                    .defineInRange("intervalTicks", 600, 40, 120000);
            hallucinationRadius = builder.comment("Maximum Watcher distance at which hallucinations may be triggered.")
                    .defineInRange("radius", 48, 4, 128);
            audioEffectsEnabled = builder.comment("Allow client-side horror audio cues.")
                    .define("audioEnabled", true);
            cameraEffectsEnabled = builder.comment("Allow subtle client-side camera effects.")
                    .define("cameraEnabled", true);
            builder.pop();

            builder.push("rituals");
            ritualsEnabled = builder.comment("Enable the Echo Banishment ritual.")
                    .define("enabled", true);
            ritualRequiredTicks = builder.comment("Continuous ticks required to complete the ritual.")
                    .defineInRange("requiredTicks", 600, 100, 12000);
            ritualInterruptionRadius = builder.comment("Radius in blocks in which the Watcher can interrupt a ritual.")
                    .defineInRange("interruptionRadius", 16, 4, 64);
            ritualInterruptionPenaltyPercent = builder.comment("Percentage of ritual progress removed by an interruption.")
                    .defineInRange("interruptionPenaltyPercent", 25, 0, 100);
            ritualInterruptionCooldownTicks = builder.comment("Minimum ticks between Watcher ritual interruptions; allows the Watcher to retreat.")
                    .defineInRange("interruptionCooldownTicks", 240, 20, 12000);
            ritualBanishmentTicks = builder.comment("Temporary banishment duration in Overworld game ticks.")
                    .defineInRange("banishmentTicks", 24000, 200, 2400000);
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
