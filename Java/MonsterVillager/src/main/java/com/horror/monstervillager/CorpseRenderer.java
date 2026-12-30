package com.horror.monstervillager.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.horror.monstervillager.MonsterMod;
import com.mojang.math.Axis;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Inlocuieste render-ul ArmorStand-ului-cadavru cu un model de player
 * si textura skin-ului victimei. Tot codul este strict client-side.
 */
@Mod.EventBusSubscriber(modid = MonsterMod.ID, value = Dist.CLIENT)
public final class CorpseRenderer {
    private static final String CORPSE_NAME = "monstervillager_corpse";
    private static final Map<ArmorStand, CachedModel> MODELS = new WeakHashMap<>();

    private CorpseRenderer() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof ArmorStand stand)
                || stand.getCustomName() == null
                || !CORPSE_NAME.equals(stand.getCustomName().getString())) {
            return;
        }

        ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
        CompoundTag owner = head.getTagElement("SkullOwner");
        if (owner == null) {
            return;
        }

        GameProfile profile;
        try {
            profile = NbtUtils.readGameProfile(owner);
        } catch (RuntimeException exception) {
            return;
        }
        if (profile == null || profile.getId() == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ResourceLocation skinTexture = minecraft.getSkinManager().getInsecureSkinLocation(profile);
        CachedModel cached = MODELS.get(stand);
        if (cached == null || !cached.profileId.equals(profile.getId())) {
            cached = new CachedModel(profile.getId(),
                    new PlayerModel<>(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), false));
            MODELS.put(stand, cached);
        }

        event.setCanceled(true);
        PlayerModel<?> model = cached.model;
        model.young = false;
        model.crouching = false;
        model.attackTime = 0F;
        model.riding = false;
        model.leftArm.xRot = -0.12F;
        model.rightArm.xRot = 0.18F;
        model.leftArm.zRot = 1.25F;
        model.rightArm.zRot = -1.05F;
        model.leftLeg.xRot = -0.08F;
        model.rightLeg.xRot = 0.12F;
        model.leftLeg.zRot = 0.08F;
        model.rightLeg.zRot = -0.08F;
        model.head.xRot = 0.18F;
        model.head.yRot = 0F;
        model.head.zRot = 0F;

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0D, 0.72D, 0D);
        pose.mulPose(Axis.ZP.rotationDegrees(90F));
        pose.translate(0D, -0.72D, 0D);
        pose.scale(0.94F, 0.94F, 0.94F);
        VertexConsumer consumer = event.getMultiBufferSource().getBuffer(
                RenderType.entityCutoutNoCull(skinTexture));
        model.renderToBuffer(pose, consumer, event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        pose.popPose();
    }

    private record CachedModel(UUID profileId, PlayerModel<?> model) {
    }
}
