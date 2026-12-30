package com.horror.monstervillager;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MonsterMod.ID)
public class CommonEvents {

    /** Fiecare sat generat primeste un impostor. */
    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel level)) return;
        if (level.getGameTime() % 60 != 0) return;
        for (ServerPlayer p : level.players()) {
            for (Villager v : level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(80, 40, 80))) {
                StructureStart start = level.structureManager().getStructureWithPieceAt(v.blockPosition(), StructureTags.VILLAGE);
                if (!start.isValid()) continue;
                VillageData data = VillageData.get(level);
                long key = start.getChunkPos().toLong();
                if (data.villages.contains(key)) continue;
                StalkerEntity s = MonsterMod.STALKER.get().create(level);
                if (s == null) continue;
                s.moveTo(v.getX(), v.getY(), v.getZ(), v.getYRot(), 0F);
                if (level.addFreshEntity(s)) {
                    data.villages.add(key);
                    data.setDirty();
                }
            }
        }
    }

    @SubscribeEvent
    public static void mount(EntityMountEvent e) {
        if (e.getLevel().isClientSide || !e.isDismounting()) return;
        if (e.getEntityBeingMounted() instanceof StalkerEntity s && e.getEntityMounting() instanceof LivingEntity rider
                && s.isActive() && !s.releasing && s.isAlive() && !s.isRemoved()
                && rider.isAlive() && !rider.isRemoved()) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent              public static void attack(LivingAttackEvent e) {                  if (e.getEntity().getVehicle() instanceof StalkerEntity s && s.isActive()
                && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {                      e.setCanceled(true);
        }              }

    /** Ordine din chat: "!vino", "!give @s diamond", "!omoara zombie". */
    @SubscribeEvent
    public static void chat(ServerChatEvent e) {
        String text = e.getRawText();
        if (!text.startsWith("!") || text.length() < 2) return;
        ServerPlayer p = e.getPlayer();
        StalkerEntity s = Pet.nearest(p);
        if (s == null) return;
        e.setCanceled(true);
        Pet.chat(p, s, text.substring(1));
    }

    /** Repara mob-urile ramase inghetate daca serverul s-a oprit in timpul scenei. */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || !e.loadedFromDisk() || !(e.getEntity() instanceof Mob m)) return;
        if (m.getPersistentData().getBoolean("mv_frozen")) {
            m.setNoAi(false);
            m.getPersistentData().remove("mv_frozen");
        }
    }

    /** Prietenul te urmeaza si prin portaluri. */
    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        for (StalkerEntity s : Pet.owned(p)) {
            if (s.mode() != StalkerEntity.STAY && !s.isActive() && !s.isVehicle()) s.teleportNear(p);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) Controls.clear(player.getUUID());
        if (e.getEntity().getVehicle() instanceof StalkerEntity s) {
            if (s.isActive()) s.abort();
            else e.getEntity().stopRiding();
        }
    }
}
