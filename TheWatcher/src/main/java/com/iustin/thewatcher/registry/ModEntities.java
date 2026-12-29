package com.iustin.thewatcher.registry;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.entity.WatcherEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, TheWatcher.MOD_ID);

    public static final RegistryObject<EntityType<WatcherEntity>> WATCHER =
            ENTITY_TYPES.register("watcher", () -> EntityType.Builder
                    .of(WatcherEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 3.2F)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build("watcher"));

    private ModEntities() {
        throw new IllegalStateException("Registry holder");
    }
}
