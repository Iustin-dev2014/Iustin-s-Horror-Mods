package com.horror.monstervillager.client;

import com.horror.monstervillager.Controls;
import com.horror.monstervillager.MonsterMod;
import com.horror.monstervillager.Net;
import com.horror.monstervillager.Pet;
import com.horror.monstervillager.StalkerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Legatura client: deschide panoul, tine jurnalul, citeste tastele. */
@Mod.EventBusSubscriber(modid = MonsterMod.ID, value = Dist.CLIENT)
public class ClientHooks {
    public static final List<Component> LOG = new ArrayList<>();
    private static Controls.State lastSentControls = Controls.NONE;

    public static void open(Net.OpenMsg msg) {
        Minecraft.getInstance().setScreen(new CommandScreen(msg));
    }

    public static void log(Component text) {
        LOG.add(text);
        while (LOG.size() > 100) LOG.remove(0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        boolean playing = mc.player != null && mc.screen == null;
        boolean riding = playing && mc.player.getVehicle() instanceof StalkerEntity stalker
                && stalker.getControllingPassenger() == mc.player;
        Controls.State controls = new Controls.State(
                riding && mc.options.keyJump.isDown(),
                riding && ClientSetup.DOWN.isDown(),
                riding && mc.options.keySprint.isDown());
        Controls.setLocal(controls);
        if (!controls.equals(lastSentControls)) {
            Net.CHANNEL.sendToServer(new Net.ControlMsg(controls.up(), controls.down(), controls.boost()));
            lastSentControls = controls;
        }
        while (ClientSetup.PANEL.consumeClick()) {
            if (playing) Net.CHANNEL.sendToServer(new Net.ActionMsg(Net.Action.OPEN, Pet.none(), "", 0));
        }
        if (mc.level == null || mc.isPaused()) return;
        // mob-urile prinse dau disperate din picioare
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living.getVehicle() instanceof StalkerEntity s && s.isActive()) {
                living.walkAnimation.update(0.8F, 0.4F);
            }
        }
    }
}
