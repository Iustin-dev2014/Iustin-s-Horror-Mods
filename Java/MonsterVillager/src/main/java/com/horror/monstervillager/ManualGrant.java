package com.horror.monstervillager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MonsterMod.ID)
public final class ManualGrant {
    private static final String RECEIVED = "monstervillager_field_manual_received";

    private ManualGrant() { }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        CompoundTag root = player.getPersistentData();
        CompoundTag persistent = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (persistent.getBoolean(RECEIVED)) {
            return;
        }

        ItemStack manual = new ItemStack(MonsterMod.FIELD_MANUAL.get());
        if (!player.getInventory().add(manual)) {
            player.drop(manual, false);
        }

        persistent.putBoolean(RECEIVED, true);
        root.put(Player.PERSISTED_NBT_TAG, persistent);
    }
}

