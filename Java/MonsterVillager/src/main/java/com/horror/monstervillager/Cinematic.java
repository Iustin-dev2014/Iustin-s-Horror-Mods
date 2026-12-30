package com.horror.monstervillager.client;

import com.horror.monstervillager.Choreo;
import com.horror.monstervillager.MonsterMod;
import com.horror.monstervillager.StalkerEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Camera de film: o entitate invizibila, doar pe client, care urmareste scena. */
@Mod.EventBusSubscriber(modid = MonsterMod.ID, value = Dist.CLIENT)
public class Cinematic {
    private static StalkerEntity attacker;              private static ArmorStand camera;
    private static CameraType previous;              private static float shake;
    private static float side = 1F;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();                  if (mc.isPaused()) return;
        shake *= 0.8F;
        attacker = null;
        if (mc.level != null && mc.player != null && mc.player.isAlive()) {
            for (Entity en : mc.level.entitiesForRendering()) {
                if (en instanceof StalkerEntity s && s.isActive()
                        && s.victimId() == mc.player.getId()) {
                    attacker = s;
                    break;
                }
            }
        }
        if (attacker == null) {
            stop(mc);
            return;
        }
        Choreo.Phase phase = attacker.phase();
        int t = attacker.stateTicks;
        shake = Math.max(shake, Choreo.hit(phase, t));
        if (phase == Choreo.Phase.TRANSFORM && t == 36) shake = 0.7F;
        if (phase == Choreo.Phase.DRAG) shake = Math.max(shake, 0.12F);
        move(mc, phase);
    }

    private static void stop(Minecraft mc) {
        if (camera == null) return;
        if (mc.player != null) mc.setCameraEntity(mc.player);
        if (previous != null) mc.options.setCameraType(previous);
        camera = null;
        previous = null;
        shake = 0F;
    }

    private static Vec3 clip(Minecraft mc, Vec3 from, Vec3 to) {
        HitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() == HitResult.Type.MISS) return to;
        return hit.getLocation().lerp(from, 0.12);
    }

    private static void move(Minecraft mc, Choreo.Phase phase) {
        Vec3 f = attacker.forwardVec();
        Vec3 right = new Vec3(f.z, 0, -f.x);
        float[] body = Choreo.point(Choreo.victim(phase, attacker.stateTicks), 0F);
        boolean atBin = phase == Choreo.Phase.TRIES || phase == Choreo.Phase.PUNCH1 || phase == Choreo.Phase.PUNCH2;
        Vec3 focus = attacker.position().add(f.scale(atBin ? 1.1 : body[0] * 0.5)).add(0, atBin ? 2.0 : 1.9, 0);
        double distance = atBin ? 4.8 : 6.0;
        Vec3 wanted;
        if (phase == Choreo.Phase.TRANSFORM) {
            wanted = clip(mc, focus, attacker.position().add(f.scale(4)).add(right.scale(1.4)).add(0, 2.2, 0));
        } else {
            Vec3 a = clip(mc, focus, focus.add(right.scale(distance * side)).add(f.scale(1.0)).add(0, 0.7, 0));
            Vec3 b = clip(mc, focus, focus.add(right.scale(-distance * side)).add(f.scale(1.0)).add(0, 0.7, 0));
            if (b.distanceTo(focus) > a.distanceTo(focus) + 2) {
                side = -side;
                a = b;
            }
            wanted = a;
        }

        boolean first = camera == null;
        if (first) {
            previous = mc.options.getCameraType();
            camera = new ArmorStand(mc.level, wanted.x, wanted.y, wanted.z);
        }
        float eye = camera.getEyeHeight();
        Vec3 old = first ? wanted : camera.position().add(0, eye, 0);
        Vec3 now = old.lerp(wanted, first ? 1.0 : 0.2);
        Vec3 d = focus.subtract(now);
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        float lastYaw = first ? yaw : camera.getYRot();
        float lastPitch = first ? pitch : camera.getXRot();
        yaw = lastYaw + Mth.wrapDegrees(yaw - lastYaw);
        camera.setPos(now.x, now.y - eye, now.z);
        camera.xo = camera.xOld = old.x;
        camera.yo = camera.yOld = old.y - eye;
        camera.zo = camera.zOld = old.z;
        camera.yRotO = camera.yHeadRotO = lastYaw;
        camera.xRotO = lastPitch;
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.yHeadRot = yaw;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (camera != null) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        if (attacker == null) return;
        float time = (float) (System.currentTimeMillis() % 100000L) / 18F;
        e.setPitch(e.getPitch() + Mth.sin(time * 1.7F) * shake * 3.5F);
        e.setYaw(e.getYaw() + Mth.cos(time * 2.3F) * shake * 3.5F);
        e.setRoll(e.getRoll() + Mth.sin(time * 1.1F) * shake * 7F);
    }

    @SubscribeEvent
    public static void input(MovementInputUpdateEvent e) {
        if (attacker == null) return;
        Input in = e.getInput();
        in.leftImpulse = 0;
        in.forwardImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post e) {
        if (attacker == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = e.getWindow().getGuiScaledWidth();
        int h = e.getWindow().getGuiScaledHeight();
        int red = (int) (Mth.clamp(shake - 0.3F, 0F, 1F) * 70F);
        if (red > 4) g.fill(0, 0, w, h, (red << 24) | 0x8A0000);
        int bar = (int) (h * 0.09F);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
    }
}
