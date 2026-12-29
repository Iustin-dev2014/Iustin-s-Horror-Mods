package com.iustin.thewatcher;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.registry.ModEntities;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(TheWatcher.MOD_ID)
public final class TheWatcher {
    public static final String MOD_ID = "the_watcher";

    public TheWatcher() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITY_TYPES.register(modEventBus);
        modEventBus.addListener(this::registerEntityAttributes);
        ModLoadingContext.get().registerConfig(
                ModConfig.Type.SERVER,
                WatcherConfig.SERVER_SPEC,
                "the_watcher-server.toml"
        );
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.WATCHER.get(),
                com.iustin.thewatcher.entity.WatcherEntity.createAttributes().build());
    }
}
