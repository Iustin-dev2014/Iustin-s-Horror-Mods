package com.iustin.thewatcher.event;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.fear.FearGameplayService;
import com.iustin.thewatcher.gamemode.GameModeOwnershipService;
import com.iustin.thewatcher.ritual.RitualService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TheWatcher.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FearGameplayEvents {
    private FearGameplayEvents() {
        throw new IllegalStateException("Event subscriber");
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FearGameplayService.onPlayerLogin(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        FearGameplayService.tick(player);
        RitualService.tick(player);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            GameModeOwnershipService.onPlayerLogout(player);
            RitualService.cancelFor(player, "The ritual was abandoned when its channeler disconnected.");
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RitualService.cancelFor(player, "The ritual was interrupted by the channeler's death.");
        }
    }
}
