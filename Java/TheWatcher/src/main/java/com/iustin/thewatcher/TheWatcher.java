package com.iustin.thewatcher;

import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.entity.WatcherEntity;
import com.iustin.thewatcher.network.WatcherNetwork;
import com.iustin.thewatcher.persistence.RecoveryService;
import com.iustin.thewatcher.registry.ModEntities;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.server.ServerLifecycleHooks;

@net.minecraftforge.fml.common.Mod(TheWatcher.MOD_ID)
public final class TheWatcher {
    public static final String MOD_ID = "the_watcher";

    public TheWatcher(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();
        ModEntities.ENTITY_TYPES.register(modEventBus);
        modEventBus.addListener(this::registerEntityAttributes);
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onConfigReloading);
        context.registerConfig(
                ModConfig.Type.SERVER,
                WatcherConfig.SERVER_SPEC,
                "the_watcher-server.toml"
        );
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.WATCHER.get(), WatcherEntity.createAttributes().build());
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(WatcherNetwork::register);
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (!MOD_ID.equals(event.getConfig().getModId())
                || event.getConfig().getType() != ModConfig.Type.SERVER
                || (WatcherConfig.SERVER.enabled.get()
                && WatcherConfig.SERVER.worldManipulationEnabled.get()
                && WatcherConfig.SERVER.gameModeManipulationEnabled.get())) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.execute(() -> RecoveryService.recover(server));
        }
    }
}
