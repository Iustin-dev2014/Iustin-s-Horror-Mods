package com.iustin.thewatcher.ritual;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.persistence.RitualWorldData;
import com.iustin.thewatcher.persistence.WatcherCoordinator;
import com.iustin.thewatcher.persistence.WorldStateData;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TheWatcher.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RitualService {
    private RitualService() {
        throw new IllegalStateException("Ritual service");
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide
                || !(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        ItemStack held = player.getItemInHand(event.getHand());
        BlockPos altar = event.getPos();
        if (!held.is(Items.ECHO_SHARD)
                || !event.getLevel().getBlockState(altar).is(Blocks.LODESTONE)
                || !WatcherConfig.SERVER.ritualsEnabled.get()) {
            return;
        }

        ServerLevel level = player.serverLevel();
        MinecraftServer server = level.getServer();
        RitualWorldData data = RitualWorldData.get(server);
        long overworldTime = server.overworld().getGameTime();

        if (data.isBanished(overworldTime)) {
            player.displayClientMessage(Component.literal("The Watcher is temporarily banished. The altar remains dormant."), true);
            return;
        }
        if (data.getActiveSession().isPresent()) {
            player.displayClientMessage(Component.literal("Another Echo Banishment ritual is already in progress."), true);
            return;
        }
        if (player.distanceToSqr(Vec3.atCenterOf(altar)) > square(RitualDefinition.ECHO_BANISHMENT.channelerLeashRadius())
                || !isValidAltar(level, altar)) {
            player.displayClientMessage(Component.literal("The Echo Banishment altar is incomplete."), true);
            return;
        }

        WatcherEntity watcher = findWatcher(level, altar, RitualDefinition.ECHO_BANISHMENT.activationRadius());
        if (watcher == null
                || !WatcherCoordinator.getActiveWatcherId(server)
                        .filter(watcher.getUUID()::equals)
                        .isPresent()) {
            player.displayClientMessage(Component.literal("The altar responds to no canonical Watcher presence."), true);
            return;
        }

        data.begin(new RitualWorldData.RitualSession(
                level.dimension().location(),
                altar,
                player.getUUID(),
                watcher.getUUID(),
                0,
                overworldTime
        ));
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        player.displayClientMessage(
                Component.literal("Echo Banishment started. Remain beside the altar and survive the Watcher's interruptions."),
                true
        );
    }

    public static void tick(ServerPlayer player) {
        MinecraftServer server = player.serverLevel().getServer();
        RitualWorldData data = RitualWorldData.get(server);
        RitualWorldData.RitualSession session = data.getActiveSession().orElse(null);
        if (session == null || !session.channeler().equals(player.getUUID())) {
            return;
        }
        if (!WatcherConfig.SERVER.enabled.get() || !WatcherConfig.SERVER.ritualsEnabled.get()) {
            cancelFor(player, "The Echo Banishment ritual was disabled by configuration.");
            return;
        }

        if (!player.isAlive()
                || !player.serverLevel().dimension().location().equals(session.dimension())
                || player.distanceToSqr(Vec3.atCenterOf(session.altar())) > square(RitualDefinition.ECHO_BANISHMENT.channelerLeashRadius())) {
            cancelFor(player, "The Echo Banishment ritual lost its channeler.");
            return;
        }

        ResourceKey<Level> dimensionKey = ResourceKey.create(Registries.DIMENSION, session.dimension());
        ServerLevel ritualLevel = server.getLevel(dimensionKey);
        if (ritualLevel == null || !isValidAltar(ritualLevel, session.altar())) {
            cancelFor(player, "The Echo Banishment altar was disrupted.");
            return;
        }
        if (!WatcherCoordinator.getActiveWatcherId(server)
                .filter(session.watcherId()::equals)
                .isPresent()) {
            cancelFor(player, "The Watcher is no longer bound to this ritual.");
            return;
        }

        long gameTime = server.overworld().getGameTime();
        WatcherEntity watcher = findWatcher(server, session.watcherId());
        double activationRadiusSquared = RitualDefinition.ECHO_BANISHMENT.activationRadius()
                * (double) RitualDefinition.ECHO_BANISHMENT.activationRadius();
        if (watcher == null
                || watcher.level() != ritualLevel
                || watcher.distanceToSqr(Vec3.atCenterOf(session.altar())) > activationRadiusSquared) {
            if (gameTime >= session.nextInterruptionGameTime()) {
                data.updateProgress(
                        session.progress(),
                        gameTime + WatcherConfig.SERVER.ritualInterruptionCooldownTicks.get()
                );
                player.displayClientMessage(
                        Component.literal("The ritual is suspended: the Watcher has withdrawn beyond the altar's reach."),
                        true
                );
            }
            return;
        }
        int requiredTicks = WatcherConfig.SERVER.ritualRequiredTicks.get();
        int progress = session.progress();
        int interruptionPenalty = WatcherConfig.SERVER.ritualInterruptionPenaltyPercent.get();
        int interruptionRadius = WatcherConfig.SERVER.ritualInterruptionRadius.get();
        boolean canInterrupt = RitualProgressPolicy.canInterrupt(
                watcher.distanceToSqr(player),
                interruptionRadius,
                watcher.hasLineOfSight(player)
        );

        if (canInterrupt && gameTime >= session.nextInterruptionGameTime()) {
            progress = RitualProgressPolicy.afterInterruption(progress, requiredTicks, interruptionPenalty);
            long nextInterruption = gameTime + WatcherConfig.SERVER.ritualInterruptionCooldownTicks.get();
            data.updateProgress(progress, nextInterruption);
            watcher.interruptRitual(player, ritualLevel.getGameTime());
            player.displayClientMessage(
                    Component.literal("THE WATCHER INTERRUPTED THE RITUAL — progress reduced to "
                            + Math.round(progress * 100.0D / requiredTicks) + "%."),
                    true
            );
            return;
        }

        progress = Math.min(requiredTicks, progress + 1);
        data.updateProgress(progress, session.nextInterruptionGameTime());
        if (progress >= requiredTicks) {
            data.completeBanishment(
                    session.watcherId(),
                    gameTime + WatcherConfig.SERVER.ritualBanishmentTicks.get()
            );
            WatcherEntity banishedWatcher = findWatcher(server, session.watcherId());
            if (banishedWatcher != null && !banishedWatcher.isRemoved()) {
                banishedWatcher.discard();
            } else {
                WorldStateData.get(server).releaseWatcher(session.watcherId());
            }
            player.displayClientMessage(
                    Component.literal("THE WATCHER HAS BEEN BANISHED. The world is temporarily safe."),
                    true
            );
        } else if (progress % 100 == 0) {
            player.displayClientMessage(
                    Component.literal("Echo Banishment: " + Math.round(progress * 100.0D / requiredTicks) + "%"),
                    true
            );
        }
    }

    public static void cancelFor(ServerPlayer player, String reason) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(reason, "reason");
        RitualWorldData data = RitualWorldData.get(player.serverLevel().getServer());
        if (data.cancel(player.getUUID())) {
            player.displayClientMessage(Component.literal(reason), true);
        }
    }

    public static boolean isBanishmentActive(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        return RitualWorldData.get(server).isBanished(server.overworld().getGameTime());
    }

    public static boolean isWatcherBanishmentActive(MinecraftServer server, UUID watcherId) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(watcherId, "watcherId");
        return RitualWorldData.get(server).isBanished(watcherId, server.overworld().getGameTime());
    }

    private static double square(double value) {
        return value * value;
    }

    private static boolean isValidAltar(ServerLevel level, BlockPos center) {
        if (!level.hasChunkAt(center)) {
            return false;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pillar = center.relative(direction);
            BlockPos torch = pillar.above();
            if (!level.hasChunkAt(pillar)
                    || !level.hasChunkAt(torch)
                    || !level.getBlockState(pillar).is(Blocks.CRYING_OBSIDIAN)
                    || !level.getBlockState(torch).is(Blocks.SOUL_TORCH)) {
                return false;
            }
        }
        return true;
    }

    private static WatcherEntity findWatcher(ServerLevel level, BlockPos center, int radius) {
        double radiusSquared = radius * (double) radius;
        AABB searchArea = new AABB(center).inflate(radius);
        List<WatcherEntity> watchers = level.getEntitiesOfClass(
                WatcherEntity.class,
                searchArea,
                watcher -> watcher.isAlive()
                        && watcher.distanceToSqr(Vec3.atCenterOf(center)) <= radiusSquared
        );
        return watchers.stream()
                .min((left, right) -> Double.compare(
                        left.distanceToSqr(Vec3.atCenterOf(center)),
                        right.distanceToSqr(Vec3.atCenterOf(center))
                ))
                .orElse(null);
    }

    private static WatcherEntity findWatcher(MinecraftServer server, UUID watcherId) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(watcherId);
            if (entity instanceof WatcherEntity watcher && !watcher.isRemoved()) {
                return watcher;
            }
        }
        return null;
    }
}
