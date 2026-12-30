package com.horror.monstervillager.client;

import com.horror.monstervillager.Choreo;
import com.horror.monstervillager.MonsterMod;
import com.horror.monstervillager.StalkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class StalkerRenderer extends MobRenderer<StalkerEntity, StalkerModel> {
    public static final float GUARDIAN_SCALE = 1.6F;

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(MonsterMod.ID, "textures/entity/" + name + ".png");
    }

    private static final ResourceLocation TEXTURE = texture("monster_villager");
    private static final ResourceLocation GUARDIAN = texture("guardian");
    private static final RenderType EYES = RenderType.eyes(texture("monster_villager_eyes"));
    private static final RenderType GUARDIAN_EYES = RenderType.eyes(texture("guardian_eyes"));

    public StalkerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new StalkerModel(ctx.bakeLayer(ClientSetup.LAYER)), 0.6F);
        addLayer(new RenderLayer<StalkerEntity, StalkerModel>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, StalkerEntity e, float limb, float amount,
                               float partial, float age, float headYaw, float headPitch) {
                VertexConsumer buffer = buffers.getBuffer(e.isGuardian() ? GUARDIAN_EYES : EYES);
                getParentModel().renderToBuffer(pose, buffer, 15728640, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
            }
        });
    }

    /** 0..1: cat de departe e transformarea in/din Gardian. */
    private static float morph(StalkerEntity e, float partial) {
        return Mth.clamp((e.morphTicks + partial) / StalkerEntity.MORPH_TICKS, 0F, 1F);
    }

    @Override              protected void setupRotations(StalkerEntity e, PoseStack pose, float age, float yaw, float partial) {
        int emId = e.emoteId();
        if (emId > 0 && !e.isActive()) {
            float emT = e.emoteTicks + partial;
            float in = Mth.clamp(Math.min(emT / 8F, (StalkerEntity.EMOTE_LENGTH - emT) / 8F), 0F, 1F);
            float wave = Mth.sin(emT * 0.5F);
            switch (emId) {
                case 1 -> { // dans
                    pose.translate(wave * 0.3F * in, Math.abs(wave) * 0.25F * in, 0);
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(wave * 45F * in));
                }
                case 2 -> pose.translate(0, Math.abs(Mth.sin(emT * 0.3F)) * 0.9F * in, 0); // sarituri
                case 3 -> { // plecaciune
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180F - yaw));
                    pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-55F * in));
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw - 180F));
                }
                case 4 -> pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(Mth.sin(emT * 1.1F) * 35F * in)); // refuz
                case 5 -> pose.scale(1F + 0.45F * in, 1F + 0.45F * in, 1F + 0.45F * in); // furie
                case 6 -> pose.translate(0, (1.2F + wave * 0.15F) * in, 0); // levitatie
                case 7 -> pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(emT * 36F)); // vartej
                case 8 -> { // salt peste cap
                    float f = Mth.clamp((emT - 10F) / 30F, 0F, 1F);
                    pose.translate(0, Mth.sin(f * Mth.PI) * 1.5F + 1F, 0);
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180F - yaw));
                    pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(f * 360F));
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw - 180F));
                    pose.translate(0, -1F, 0);
                }
                case 9 -> { // legananat
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180F - yaw));
                    pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.sin(emT * 0.3F) * 20F * in));
                    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw - 180F));
                }
                case 10 -> pose.translate(Mth.sin(emT * 2.7F) * 0.08F * in, 0, Mth.cos(emT * 3.1F) * 0.08F * in); // tremurat
                case 11 -> pose.scale(1F + 0.3F * in, 1F - 0.45F * in, 1F + 0.3F * in); // turtit
                case 12 -> pose.scale(1F - 0.3F * in, 1F + 0.8F * in, 1F - 0.3F * in); // intins
                default -> { }
            }
        }
        float k = morph(e, partial);
        if (k < 1F) {
            pose.translate(0, Mth.sin(k * Mth.PI) * 0.8F, 0);
            pose.mulPose(Axis.YP.rotationDegrees((1F - k) * (1F - k) * 1080F));
        }
        super.setupRotations(e, pose, age, yaw, partial);
    }

    @Override
    protected void scale(StalkerEntity e, PoseStack pose, float partial) {
        float s = 0.94F;
        float k = morph(e, partial);
        if (e.isBrutal() && e.isActive()) {
            s = Mth.lerp(Mth.clamp(e.animTime(partial) / 18F, 0F, 1F), StalkerModel.SCALE, 1.95F);
        } else if (e.isGuardian()) {
            s = GUARDIAN_SCALE;
        } else if (e.phase() == Choreo.Phase.TRANSFORM || e.phase() == Choreo.Phase.WEAPON_TRANSFORM) {
            s = Mth.lerp(Mth.clamp(e.animTime(partial) / Choreo.APPEAR, 0F, 1F), 0.94F, StalkerModel.SCALE);
        } else if (e.isActive()) {
            s = StalkerModel.SCALE;
        }
        if (k < 1F) s *= 0.3F + 0.7F * k + Mth.sin(k * Mth.PI) * 0.15F;
        pose.scale(s, s, s);
        shadowRadius = e.isGuardian() ? 1.8F : 0.6F;
    }

    @Override
    public ResourceLocation getTextureLocation(StalkerEntity e) { return e.isGuardian() ? GUARDIAN : TEXTURE; }
}
