package com.horror.monstervillager;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Command Block-ul blestemat: cheia imblanzirii. */
public class CursedItem extends Item {
    public CursedItem(Properties properties) { super(properties); }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Ceva din el iti sopteste comenzi...").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        lines.add(Component.literal("Click dreapta pe satenul-monstru").withStyle(ChatFormatting.DARK_RED));
        lines.add(Component.literal("abc123xyz").withStyle(ChatFormatting.OBFUSCATED, ChatFormatting.RED));
    }

    /** Soapte rare cat il tii in mana. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide && selected && level.random.nextInt(260) == 0) {
            level.playSound(null, holder.blockPosition(), SoundEvents.WARDEN_NEARBY_CLOSEST, SoundSource.PLAYERS, 0.5F, 1.6F);
        }
    }
}
