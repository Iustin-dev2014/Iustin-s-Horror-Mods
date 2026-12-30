package com.horror.monstervillager.client;

import com.horror.monstervillager.Choreo;
import com.horror.monstervillager.MonsterMod;
import com.horror.monstervillager.StalkerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/** Deseneaza victima prinsa (jucator sau mob), cu propriile animatii. */
@Mod.EventBusSubscriber(modid = MonsterMod.ID, value = Dist.CLIENT)
public class VictimAnimator {
    /** Viteza zbaterii: 1 = vechea viteza. Mai mic = mai calm. */
    private static final float SPEED = 0.6F;

    private static boolean pushed;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderPlayerEvent.Pre e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer p)) return;
        if (!(p.getVehicle() instanceof StalkerEntity s) || !s.isActive()) return;
        e.setCanceled(true);
        Choreo.Phase phase = s.phase();
        float partial = e.getPartialTick();
        float t = s.animTime(partial);
        if (phase == Choreo.Phase.PUNCH2 && t >= Choreo.GONE) return;
        if (phase == Choreo.Phase.SPIT || phase == Choreo.Phase.AFTER) return;

        PlayerModel<AbstractClientPlayer> model = e.getRenderer().getModel();
        animate(model, phase, t);

        PoseStack stack = e.getPoseStack();
        stack.pushPose();
        float heading = place(stack, s, p, partial, t, 1F);
        stack.translate(0, -Choreo.HALF, 0);
        stack.mulPose(Axis.YP.rotationDegrees(180F - (heading + 180F)));
        if (phase == Choreo.Phase.DRAG) stack.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.2F) * 22F));
        stack.scale(-0.9375F, -0.9375F, 0.9375F);
        stack.translate(0, -1.501F, 0);
        model.renderToBuffer(stack, e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(p.getSkinTextureLocation())),
                e.getPackedLight(), squash(phase, t) > 0.4F ? OverlayTexture.pack(0, 3) : OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        stack.popPose();
    }

    /** Mob-urile folosesc renderul lor, dar mutat, rasturnat si turtit ca jucatorul. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void mobPre(RenderLivingEvent.Pre<?, ?> e) {
        LivingEntity mob = e.getEntity();
        if (mob instanceof Player || !(mob.getVehicle() instanceof StalkerEntity s) || !s.isActive()) return;
        float partial = e.getPartialTick();
        float t = s.animTime(partial);
        if (s.phase() == Choreo.Phase.PUNCH2 && t >= Choreo.GONE) {
            e.setCanceled(true);
            return;
        }
        float height = mob.getBbHeight();
        float fit = Math.min(1F, 1.9F / Math.max(height, mob.getBbWidth() * 1.6F));
        PoseStack stack = e.getPoseStack();
        stack.pushPose();
        pushed = true;
        float heading = place(stack, s, mob, partial, t, fit);
        stack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 1.1F * SPEED) * 7F));
        stack.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.8F * SPEED) * 14F));
        stack.translate(0, -height / 2F, 0);
        float yaw = heading + 180F;
        mob.yBodyRot = mob.yBodyRotO = yaw;
        mob.yHeadRot = mob.yHeadRotO = yaw + Mth.sin(t * 1.3F * SPEED) * 35F;
    }

    @SubscribeEvent
    public static void mobPost(RenderLivingEvent.Post<?, ?> e) {
        if (!pushed || e.getEntity() instanceof Player) return;
        e.getPoseStack().popPose();
        pushed = false;
    }

    /** Duce originea in centrul victimei, aplica rasturnarea si turtirea. Intoarce directia. */
    private static float place(PoseStack stack, StalkerEntity s, LivingEntity victim, float partial, float t, float fit) {
        Choreo.Phase phase = s.phase();
        float[] body = Choreo.victim(phase, t);
        // pozitia exacta, lipita de mana creaturii
        Vec3 offset = s.toWorld(s.getPosition(partial), Choreo.point(body, 0F)).subtract(victim.getPosition(partial)).add(s.groupOffset(victim));
        if (s.isMulti()) fit *= 0.6F; // mai mici, ca sa incapa toate
        float heading = s.facing() + body[3];
        float a = heading * Mth.DEG_TO_RAD;
        stack.translate(offset.x, offset.y, offset.z);
        stack.mulPose(new Quaternionf().rotationAxis(body[2] * Mth.DEG_TO_RAD, Mth.cos(a), 0F, Mth.sin(a)));

        float squash = squash(phase, t);
        float swallow = phase == Choreo.Phase.DEVOUR
                ? Mth.lerp(Mth.clamp((t - 38F) / 38F, 0F, 1F), 1F, 0.18F) : 1F;
        // cat e in composter se ingusteaza ca sa incapa
        float narrow = 1F;
        if (phase == Choreo.Phase.TRIES) narrow = Choreo.key(t, Choreo.TRY3 - 4, 1F, Choreo.TRY3, 0.75F);
        if (phase == Choreo.Phase.PUNCH1 || phase == Choreo.Phase.PUNCH2) narrow = 0.75F;
        stack.scale(fit * narrow * swallow * (1F + squash * 0.3F), fit * swallow * (1F - squash * 0.25F), fit * narrow * swallow * (1F + squash * 0.3F));
        return heading;
    }

    private static float squash(Choreo.Phase phase, float t) {
        return switch (phase) {
            case SLAM -> Math.max(pulse(t, Choreo.SLAM1), pulse(t, Choreo.SLAM2));
            case TRIES -> Math.max(pulse(t, Choreo.TRY1), Math.max(pulse(t, Choreo.TRY2), pulse(t, Choreo.TRY3)));
            case PUNCH1 -> pulse(t, Choreo.HIT1);
            case PUNCH2 -> pulse(t, Choreo.HIT2);
            default -> 0F;
        };
    }

    private static float pulse(float t, int hit) {
        float d = t - hit;
        return d < 0F || d > 6F ? 0F : 1F - d / 6F;
    }

    private static void rot(ModelPart part, float x, float y, float z) {
        part.xRot = x;
        part.yRot = y;
        part.zRot = z;
    }

    /** Zbatere: power = cat de tare, up = directia bratelor. */
    private static void flail(PlayerModel<AbstractClientPlayer> m, float time, float power, float up) {
        float t = time * SPEED;
        float p = power * 0.85F;
        rot(m.rightArm, up + Mth.sin(t * 1.3F) * 1.3F * p, Mth.sin(t * 0.9F) * 0.4F * p, 0.5F + Mth.cos(t * 1.7F) * 0.6F * p);
        rot(m.leftArm, up + Mth.cos(t * 1.5F) * 1.3F * p, -Mth.sin(t * 1.1F) * 0.4F * p, -0.5F - Mth.sin(t * 1.9F) * 0.6F * p);
        rot(m.head, Mth.sin(t * 1.1F) * 0.5F * p, Mth.sin(t * 1.5F) * 0.8F * p, Mth.cos(t * 0.8F) * 0.3F * p);
        rot(m.rightLeg, Mth.sin(t * 1.4F) * 0.9F * p, 0, 0.12F);
        rot(m.leftLeg, -Mth.sin(t * 1.4F) * 0.9F * p, 0, -0.12F);
    }

    /** Lat la pamant dupa izbitura. */
    private static void sprawl(PlayerModel<AbstractClientPlayer> m, float t, float twitch) {
        float j = Mth.sin(t * 3F * SPEED) * twitch;
        rot(m.rightArm, -2.6F + j * 0.3F, 0, 1.1F);
        rot(m.leftArm, -2.3F - j * 0.3F, 0, -1.3F);
        rot(m.head, -0.35F + j * 0.25F, 0.5F, 0.2F);
        rot(m.rightLeg, j * 0.4F, 0, 0.45F);
        rot(m.leftLeg, -0.2F - j * 0.4F, 0, -0.35F);
    }

    private static void animate(PlayerModel<AbstractClientPlayer> m, Choreo.Phase phase, float t) {
        m.setAllVisible(true);
        m.young = false;
        m.head.y = 0;
        m.body.y = 0;
        m.rightArm.y = m.leftArm.y = 2;
        m.rightLeg.y = m.leftLeg.y = 12;
        m.rightLeg.z = m.leftLeg.z = 0;
        rot(m.head, 0, 0, 0);
        rot(m.body, 0, 0, 0);
        rot(m.rightArm, 0, 0, 0.08F);
        rot(m.leftArm, 0, 0, -0.08F);
        rot(m.rightLeg, 0, 0, 0);
        rot(m.leftLeg, 0, 0, 0);

        switch (phase) {
            case GRAB -> {
                if (t > 12F) flail(m, t, Choreo.key(t, 12, 0.2F, 30, 1F), Choreo.key(t, 12, -0.5F, 36, -2.6F));
            }
            case SLAM -> {
                if (t >= Choreo.SLAM1 && t < 34F) sprawl(m, t, Choreo.key(t, Choreo.SLAM1, 1, 30, 0));
                else if (t >= Choreo.SLAM2) sprawl(m, t, Choreo.key(t, Choreo.SLAM2, 1, 70, 0.1F));
                else flail(m, t, t < 34F ? 1F : 0.7F, -2.4F);
            }
            case REGRAB -> flail(m, t, Choreo.key(t, 0, 0.1F, 20, 0.9F), -2.8F);
            case DRAG -> {
                // se agata de pamant cu mainile pe rand
                float c = Mth.sin(t * 0.38F);
                rot(m.rightArm, -2.7F + c * 0.5F, 0, 0.35F + Math.max(0F, c) * 0.45F);
                rot(m.leftArm, -2.7F - c * 0.5F, 0, -0.35F - Math.max(0F, -c) * 0.45F);
                rot(m.head, -0.6F + Mth.sin(t * 0.55F) * 0.18F, Mth.sin(t * 0.22F) * 0.8F, 0);
                rot(m.rightLeg, Mth.sin(t * 0.8F) * 0.45F, 0, 0.15F);
                rot(m.leftLeg, -0.1F, 0, -0.1F);
            }
            case LIFT -> flail(m, t, 1F, -2.5F);
            case TRIES -> {
                flail(m, t, t < Choreo.TRY3 ? 0.9F : 0.5F, -2.9F);
                // se proptesc mainile de marginea composterului
                float brace = Math.max(Choreo.key(t, 5, 0, Choreo.TRY1, 1, 16, 1, 21, 0),
                        Choreo.key(t, 29, 0, Choreo.TRY2, 1, 40, 1, 45, 0));
                m.rightArm.xRot = Mth.lerp(brace, m.rightArm.xRot, -2.3F);
                m.rightArm.zRot = Mth.lerp(brace, m.rightArm.zRot, 1.25F);
                m.leftArm.xRot = Mth.lerp(brace, m.leftArm.xRot, -2.3F);
                m.leftArm.zRot = Mth.lerp(brace, m.leftArm.zRot, -1.25F);
                if (t >= Choreo.TRY3) {
                    rot(m.rightArm, -3.1F, 0, 0);
                    rot(m.leftArm, -3.1F, 0, 0);
                }
            }                      case WEAPON_TRANSFORM -> {
                // Recul scurt si lizibil, fara rotatii bruste ale corpului.
                float recoil = Choreo.key(t, 0, 0.15F, 10, 0.45F, 18, 0.75F, 26, 0.35F, 44, 0.1F);
                rot(m.rightArm, -2.7F, 0F, 0.25F);
                rot(m.leftArm, -2.45F, 0F, -0.25F);
                rot(m.head, -0.18F - recoil * 0.22F, Mth.sin(t * 0.18F) * 0.12F, 0F);
                rot(m.body, recoil * 0.12F, 0F, 0F);
                rot(m.rightLeg, 0.08F, 0F, 0.08F);
                rot(m.leftLeg, -0.08F, 0F, -0.08F);
            }
            case DEVOUR_GRAB -> {
                float struggle = Choreo.key(t, 0, 0.5F, 12, 0.8F, 28, 0.35F, 42, 0.12F);
                flail(m, t, struggle, -1.8F);
                rot(m.head, -0.2F + Mth.sin(t * 0.24F) * 0.08F, Mth.sin(t * 0.22F) * 0.12F, 0F);
            }
            case DEVOUR -> {
                float struggle = 1F - Mth.clamp((t - 12F) / 42F, 0F, 1F);
                if (t < 54F) {
                    float motion = Mth.sin(t * 0.24F) * struggle;
                    rot(m.rightArm, -1.4F + motion * 0.45F, 0F, 0.35F);
                    rot(m.leftArm, -1.35F - motion * 0.45F, 0F, -0.35F);
                    rot(m.rightLeg, motion * 0.25F, 0F, 0.08F);
                    rot(m.leftLeg, -motion * 0.25F, 0F, -0.08F);
                } else {
                    sprawl(m, t, 0.02F);
                }
                rot(m.head, -0.15F + Mth.sin(t * 0.22F) * 0.06F, 0.04F, 0F);
            }
            case PUNCH1, PUNCH2 -> {
                float power = phase == Choreo.Phase.PUNCH2 ? 0.4F
                        : Choreo.key(t, 0, 0.9F, Choreo.HIT1, 0.9F, 24, 1.3F, 36, 0.4F);                          float kick = Mth.sin(t * 1.6F * SPEED) * 1.1F * power;
                rot(m.rightArm, -3.1F, 0, 0);
                rot(m.leftArm, -3.1F, 0, 0);
                rot(m.rightLeg, kick, 0, 0.1F + 0.25F * power);
                rot(m.leftLeg, -kick, 0, -0.1F - 0.25F * power);                      }
            default -> { }
        }
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }
}
