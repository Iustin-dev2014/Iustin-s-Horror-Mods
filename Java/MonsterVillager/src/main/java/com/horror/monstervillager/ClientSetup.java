package com.horror.monstervillager.client;

import com.horror.monstervillager.MonsterMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = MonsterMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientSetup {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(MonsterMod.ID, "monster_villager"), "main");
    public static final KeyMapping PANEL = new KeyMapping("key.monstervillager.panel",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.monstervillager");
    public static final KeyMapping DOWN = new KeyMapping("key.monstervillager.down",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.monstervillager");

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(LAYER, StalkerModel::createLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(MonsterMod.STALKER.get(), StalkerRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(PANEL);
        e.register(DOWN);
    }
}
