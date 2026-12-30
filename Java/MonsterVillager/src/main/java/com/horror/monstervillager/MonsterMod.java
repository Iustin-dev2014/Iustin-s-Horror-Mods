package com.horror.monstervillager;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;          import net.minecraft.world.item.Rarity;          import net.minecraftforge.common.ForgeSpawnEggItem;          import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;          import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(MonsterMod.ID)
public class MonsterMod {
    public static final String ID = "monstervillager";

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    public static final RegistryObject<EntityType<StalkerEntity>> STALKER = ENTITIES.register("monster_villager",
            () -> EntityType.Builder.of(StalkerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).updateInterval(1)
                    .build(ID + ":monster_villager"));

    public static final RegistryObject<Item> EGG = ITEMS.register("monster_villager_spawn_egg",
            () -> new ForgeSpawnEggItem(STALKER, 0x563C33, 0xB00000, new Item.Properties()));

    public static final RegistryObject<Item> CURSED = ITEMS.register("cursed_command_block",
            () -> new CursedItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> FIELD_MANUAL = ITEMS.register("field_manual",
            () -> new ManualItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));


    public MonsterMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::tabs);
        Net.register();
    }

    private void attributes(EntityAttributeCreationEvent e) {
        e.put(STALKER.get(), StalkerEntity.createAttributes().build());
    }

    private void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(EGG);
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) { e.accept(CURSED); e.accept(FIELD_MANUAL); }
    }
}
