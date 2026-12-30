package com.horror.monstervillager.client;

import com.horror.monstervillager.Choreo;
import com.horror.monstervillager.StalkerEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

public class StalkerModel extends HierarchicalModel<StalkerEntity> {
    public static final float SCALE = 1.15F;
    private static final float ARM = 27F;

    private final ModelPart root, human, monster, guardian;
    private final ModelPart vHead, vArms, vRight, vLeft, smile, nose;
    private final ModelPart torso, head, jaw, armR, armL, foreR, foreL, fistR, fistL, legR, legL, shinR, shinL;
    /** Cele 6 maini: 0 = armR, 1 = armL, restul apar doar la atacul multiplu. */
    private final ModelPart[] arms = new ModelPart[6], fores = new ModelPart[6], fists = new ModelPart[6];
    private final ModelPart gNeck, gHead, gJaw, halo, tail1, tail2, tail3, wingR, wingL, tipR, tipL, gFR, gFL, gBR, gBL;

    public StalkerModel(ModelPart root) {
        this.root = root;
        human = root.getChild("human");
        monster = root.getChild("monster");
        guardian = root.getChild("guardian");
        vHead = human.getChild("head");
        smile = vHead.getChild("smile");
        nose = vHead.getChild("nose");
        vArms = human.getChild("arms");
        vRight = human.getChild("legR");
        vLeft = human.getChild("legL");
        torso = monster.getChild("torso");
        head = monster.getChild("head");
        jaw = head.getChild("jaw");
        armR = monster.getChild("armR");
        armL = monster.getChild("armL");
        foreR = armR.getChild("fore");
        foreL = armL.getChild("fore");
        fistR = foreR.getChild("fist");
        fistL = foreL.getChild("fist");
        legR = monster.getChild("legR");
        legL = monster.getChild("legL");
        shinR = legR.getChild("shin");
        shinL = legL.getChild("shin");
        gNeck = guardian.getChild("neck");
        gHead = gNeck.getChild("head");
        gJaw = gHead.getChild("jaw");
        halo = gHead.getChild("halo");
        tail1 = guardian.getChild("tail1");
        tail2 = tail1.getChild("tail2");
        tail3 = tail2.getChild("tail3");
        wingR = guardian.getChild("wingR");
        wingL = guardian.getChild("wingL");
        tipR = wingR.getChild("tip");
        tipL = wingL.getChild("tip");
        gFR = guardian.getChild("legFR");
        gFL = guardian.getChild("legFL");
        gBR = guardian.getChild("legBR");
        gBL = guardian.getChild("legBL");
        for (int i = 0; i < 6; i++) {
            arms[i] = i == 0 ? armR : i == 1 ? armL : monster.getChild("extra" + i);
            fores[i] = arms[i].getChild("fore");
            fists[i] = fores[i].getChild("fist");
        }
    }

    private static CubeListBuilder cube(int u, int v, float x, float y, float z, int w, int h, int d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();

        PartDefinition h = r.addOrReplaceChild("human", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition vh = h.addOrReplaceChild("head", cube(0, 0, -4, -10, -4, 8, 10, 8), PartPose.ZERO);
        vh.addOrReplaceChild("nose", cube(32, 0, -1, -3, -6, 2, 4, 2), PartPose.ZERO);
        PartDefinition sm = vh.addOrReplaceChild("smile", cube(0, 100, -3, -1.8F, -4.4F, 6, 1, 1), PartPose.ZERO);
        sm.addOrReplaceChild("cr", cube(0, 100, -4, -2.8F, -4.4F, 1, 1, 1), PartPose.ZERO);
        sm.addOrReplaceChild("cl", cube(0, 100, 3, -2.8F, -4.4F, 1, 1, 1), PartPose.ZERO);
        sm.addOrReplaceChild("br", cube(0, 108, -4, -4.3F, -4.2F, 1, 1, 1), PartPose.ZERO);
        sm.addOrReplaceChild("bl", cube(0, 108, 3, -4.3F, -4.2F, 1, 1, 1), PartPose.ZERO);
        h.addOrReplaceChild("body", cube(0, 20, -4, 0, -3, 8, 12, 6), PartPose.ZERO);
        h.addOrReplaceChild("robe", CubeListBuilder.create().texOffs(30, 20)
                .addBox(-4.5F, 0, -3.5F, 9, 18, 7, new CubeDeformation(0.05F)), PartPose.ZERO);
        PartDefinition a = h.addOrReplaceChild("arms", cube(0, 46, -4, 2, -2, 8, 4, 4),
                PartPose.offsetAndRotation(0, 3, -1, -0.75F, 0, 0));
        a.addOrReplaceChild("r", cube(24, 46, -8, -2, -2, 4, 8, 4), PartPose.ZERO);
        a.addOrReplaceChild("l", cube(24, 46, 4, -2, -2, 4, 8, 4), PartPose.ZERO);
        h.addOrReplaceChild("legR", cube(64, 20, -2, 0, -2, 4, 12, 4), PartPose.offset(-2, 12, 0));
        h.addOrReplaceChild("legL", cube(64, 20, -2, 0, -2, 4, 12, 4), PartPose.offset(2, 12, 0));

        PartDefinition m = r.addOrReplaceChild("monster", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition t = m.addOrReplaceChild("torso",
                cube(0, 64, -5, -19, -3, 10, 18, 6).texOffs(0, 90).addBox(-4, -2, -2.5F, 8, 3, 5),
                PartPose.offset(0, 2, 0));
        for (int i = 0; i < 5; i++) {
            t.addOrReplaceChild("rib" + i, cube(40, 64, -5.5F, -15 + i * 2.4F, -3.7F, 11, 1, 1), PartPose.ZERO);
            t.addOrReplaceChild("spike" + i, cube(40, 70, -0.5F, -5, -0.5F, 1, 5, 1),
                    PartPose.offsetAndRotation(0, -16 + i * 3.2F, 3, -0.9F, 0, 0));                  }
        PartDefinition hd = m.addOrReplaceChild("head", cube(64, 0, -4, -9, -5, 8, 9, 8), PartPose.offset(0, -17, -1));
        PartDefinition jw = hd.addOrReplaceChild("jaw", cube(96, 0, -3.5F, 0, -5, 7, 3, 7), PartPose.offset(0, -1, 0));
        for (int i = 0; i < 4; i++) {
            hd.addOrReplaceChild("tu" + i, cube(104, 72, -3.5F + i * 2, -0.5F, -5, 1, 2, 1), PartPose.ZERO);
            jw.addOrReplaceChild("td" + i, cube(104, 72, -2.5F + i * 1.6F, -1.5F, -5, 1, 2, 1), PartPose.ZERO);
        }
        arm(m, "armR", -7);
        arm(m, "armL", 7);
        for (int i = 2; i < 6; i++) arm(m, "extra" + i, i % 2 == 0 ? -7 : 7);
        leg(m, "legR", -3);
        leg(m, "legL", 3);

        guardian(r.addOrReplaceChild("guardian", CubeListBuilder.create(), PartPose.ZERO));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Gardianul Celest: dragon cu aripi, coarne, aureola si sa. */
    private static void guardian(PartDefinition g) {
        g.addOrReplaceChild("body", cube(0, 0, -7, 1, -12, 14, 11, 24), PartPose.ZERO);
        g.addOrReplaceChild("saddle", cube(80, 74, -5, -1, -6, 10, 2, 9), PartPose.ZERO);
        for (int i = 0; i < 3; i++) {
            g.addOrReplaceChild("crystal" + i, cube(74, 54, -1, -5, -1, 2, 6, 2),
                    PartPose.offsetAndRotation(0, 1, i == 0 ? -10 : 1 + i * 4, -0.45F, 0, 0));
        }
        PartDefinition neck = g.addOrReplaceChild("neck", cube(76, 0, -3, -3, -10, 6, 6, 10),
                PartPose.offsetAndRotation(0, 3, -11, -0.6F, 0, 0));
        PartDefinition head = neck.addOrReplaceChild("head", cube(76, 16, -5, -5, -9, 10, 8, 10),
                PartPose.offsetAndRotation(0, 0, -9, 0.6F, 0, 0));
        head.addOrReplaceChild("snout", cube(0, 36, -3, -2, -16, 6, 4, 8), PartPose.ZERO);
        head.addOrReplaceChild("jaw", cube(28, 36, -3, 0, -9, 6, 2, 8), PartPose.offset(0, 2, -7));
        head.addOrReplaceChild("hornR", cube(56, 36, -1, -1, 0, 2, 2, 10),
                PartPose.offsetAndRotation(-3.5F, -4, -1, 0.5F, -0.3F, 0));
        head.addOrReplaceChild("hornL", cube(56, 36, -1, -1, 0, 2, 2, 10),
                PartPose.offsetAndRotation(3.5F, -4, -1, 0.5F, 0.3F, 0));
        PartDefinition halo = head.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offset(0, -10, -3));
        halo.addOrReplaceChild("front", cube(80, 62, -5, 0, -6, 10, 1, 1), PartPose.ZERO);
        halo.addOrReplaceChild("back", cube(80, 62, -5, 0, 5, 10, 1, 1), PartPose.ZERO);
        halo.addOrReplaceChild("right", cube(104, 62, -6, 0, -5, 1, 1, 10), PartPose.ZERO);
        halo.addOrReplaceChild("left", cube(104, 62, 5, 0, -5, 1, 1, 10), PartPose.ZERO);

        paw(g, "legFR", -6, -8);
        paw(g, "legFL", 6, -8);
        paw(g, "legBR", -6, 8);
        paw(g, "legBL", 6, 8);

        PartDefinition t1 = g.addOrReplaceChild("tail1", cube(0, 50, -4, -3, 0, 8, 7, 12), PartPose.offset(0, 4, 11));
        PartDefinition t2 = t1.addOrReplaceChild("tail2", cube(40, 50, -2.5F, -2.5F, 0, 5, 5, 12), PartPose.offset(0, 0, 11));
        PartDefinition t3 = t2.addOrReplaceChild("tail3", cube(0, 70, -1.5F, -1.5F, 0, 3, 3, 12), PartPose.offset(0, 0, 11));
        t3.addOrReplaceChild("tip", cube(30, 72, -4.5F, -0.5F, 0, 9, 1, 8), PartPose.offset(0, 0, 10));
        t1.addOrReplaceChild("c", cube(74, 54, -1, -5, -1, 2, 6, 2), PartPose.offsetAndRotation(0, -2, 5, -0.5F, 0, 0));
        t2.addOrReplaceChild("c", cube(74, 54, -1, -5, -1, 2, 6, 2), PartPose.offsetAndRotation(0, -1, 5, -0.5F, 0, 0));

        PartDefinition wr = g.addOrReplaceChild("wingR",
                cube(80, 56, -22, -1, -1, 22, 2, 2).texOffs(0, 88).addBox(-21, 0, 0, 20, 1, 20),
                PartPose.offset(-7, 3, -5));
        wr.addOrReplaceChild("tip",
                cube(80, 56, -22, -1, -1, 22, 2, 2).texOffs(0, 110).addBox(-22, 0, 0, 22, 1, 16),
                PartPose.offset(-21, 0, 0));
        PartDefinition wl = g.addOrReplaceChild("wingL",
                CubeListBuilder.create().mirror().texOffs(80, 56).addBox(0, -1, -1, 22, 2, 2)
                        .texOffs(0, 88).addBox(1, 0, 0, 20, 1, 20),
                PartPose.offset(7, 3, -5));
        wl.addOrReplaceChild("tip",
                CubeListBuilder.create().mirror().texOffs(80, 56).addBox(0, -1, -1, 22, 2, 2)
                        .texOffs(0, 110).addBox(0, 0, 0, 22, 1, 16),
                PartPose.offset(21, 0, 0));
    }

    private static void paw(PartDefinition g, String name, float x, float z) {
        g.addOrReplaceChild(name, cube(80, 36, -2.5F, 0, -2.5F, 5, 11, 5).texOffs(100, 36).addBox(-3, 11, -4.5F, 6, 3, 7),
                PartPose.offset(x, 10, z));
    }

    private static void arm(PartDefinition m, String name, float x) {
        PartDefinition a = m.addOrReplaceChild(name, cube(48, 72, -1.5F, 0, -1.5F, 3, 13, 3), PartPose.offset(x, -14, 0));
        PartDefinition f = a.addOrReplaceChild("fore", cube(64, 72, -1, 0, -1, 2, 13, 2), PartPose.offset(0, 13, 0));
        f.addOrReplaceChild("fist", cube(0, 64, -4, -4, -4, 8, 8, 8), PartPose.offset(0, 12, 0));
        for (int i = 0; i < 3; i++) {
            f.addOrReplaceChild("claw" + i, cube(72, 72, -0.5F, 0, -0.5F, 1, 5, 1),
                    PartPose.offsetAndRotation((i - 1) * 1.3F, 12, 0, -0.3F, 0, (1 - i) * 0.35F));
        }
    }

    private static void leg(PartDefinition m, String name, float x) {
        PartDefinition l = m.addOrReplaceChild(name, cube(80, 72, -1.5F, 0, -1.5F, 3, 11, 3), PartPose.offset(x, 2, 0));
        l.addOrReplaceChild("shin", cube(96, 72, -1, 0, -1, 2, 11, 2), PartPose.offset(0, 11, 0));
    }

    @Override
    public ModelPart root() { return root; }

    /** Duce mana exact intr-un punct {inainte, sus, dreapta}. */
    private void aim(ModelPart arm, ModelPart fore, float[] point, float weight) {
        float dx = -point[2] * 16F / SCALE - arm.x - monster.x;
        float dy = (24F - point[1] * 16F / SCALE) - arm.y - monster.y;
        float dz = (-point[0] * 16F / SCALE) - arm.z - monster.z;
        float len = Math.max(1F, Mth.sqrt(dx * dx + dy * dy + dz * dz));
        float xr = (float) Math.asin(Mth.clamp(dz / len, -1F, 1F));
        float zr = (float) Mth.atan2(-dx, dy);
        arm.xRot = Mth.rotLerp(weight, arm.xRot * Mth.RAD_TO_DEG, xr * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        arm.zRot = Mth.rotLerp(weight, arm.zRot * Mth.RAD_TO_DEG, zr * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        arm.yScale = Mth.lerp(weight, 1F, len / ARM);
        fore.xRot *= 1F - weight;
    }

    private static float[] path(float t, float[] times, float[][] points) {
        float[] out = new float[3];
        for (int c = 0; c < 3; c++) {
            float[] k = new float[times.length * 2];
            for (int i = 0; i < times.length; i++) {
                k[i * 2] = times[i];
                k[i * 2 + 1] = points[i][c];
            }
            out[c] = Choreo.key(t, k);
        }
        return out;
    }

    private void fist(ModelPart fist, ModelPart arm, float size) {
        fist.visible = size > 0.05F;
        fist.xScale = fist.zScale = size;
        fist.yScale = size / Math.max(0.3F, arm.yScale);
    }

    private void fly(StalkerEntity e, float limb, float amount, float age, float headYaw, float headPitch) {
        boolean air = !e.onGround();
        boolean smiling = e.isSmiling();
        float beat = age * (air ? 0.32F : 0.08F);
        if (air) {
            wingR.zRot = 0.15F + Mth.sin(beat) * 0.65F;
            tipR.zRot = Mth.sin(beat - 1F) * 0.55F;
            wingR.yRot = 0.1F;
            tipR.yRot = 0.15F;
        } else {
            wingR.zRot = 0.55F + Mth.sin(beat) * 0.1F;
            tipR.zRot = -0.25F;
            wingR.yRot = 0.55F;
            tipR.yRot = 0.9F;
        }
        wingL.zRot = -wingR.zRot;
        tipL.zRot = -tipR.zRot;
        wingL.yRot = -wingR.yRot;
        tipL.yRot = -tipR.yRot;

        float sway = Mth.sin(age * (smiling ? 0.3F : 0.1F));
        tail1.yRot = sway * 0.2F;
        tail2.yRot = Mth.sin(age * 0.1F - 0.8F) * 0.3F;
        tail3.yRot = Mth.sin(age * 0.1F - 1.6F) * 0.4F;
        tail1.xRot = -0.15F;
        tail3.xRot = 0.25F;

        gHead.yRot = Mth.clamp(headYaw, -45F, 45F) * Mth.DEG_TO_RAD;
        gHead.xRot += Mth.clamp(headPitch, -30F, 30F) * Mth.DEG_TO_RAD;
        gHead.zRot = smiling ? Mth.sin(age * 0.15F) * 0.2F : 0F;
        gJaw.xRot = smiling ? 0.35F + Mth.sin(age * 0.4F) * 0.1F : 0.08F;
        halo.yRot = age * 0.08F;
        halo.y += Mth.sin(age * 0.12F);

        if (air) {
            gFR.xRot = gFL.xRot = 0.7F;
            gBR.xRot = gBL.xRot = 0.9F;
        } else {
            float step = Mth.cos(limb * 0.6F) * amount * 0.8F;
            gFR.xRot = gBL.xRot = step;
            gFL.xRot = gBR.xRot = -step;
        }
        gNeck.xRot += Mth.sin(age * 0.09F) * 0.06F;
    }

    @Override
    public void setupAnim(StalkerEntity e, float limb, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        armR.xScale = armR.yScale = armR.zScale = 1F;
        armL.xScale = armL.yScale = armL.zScale = 1F;
        head.xScale = head.yScale = head.zScale = 1F;
        torso.xScale = 1F;
        vHead.yScale = 1F;
        fistR.visible = fistL.visible = false;
        smile.visible = false;
        guardian.visible = e.isGuardian();
        for (int i = 2; i < 6; i++) {
            arms[i].visible = false;
            arms[i].xScale = arms[i].yScale = arms[i].zScale = 1F;
            fists[i].visible = false;
        }
        if (e.isGuardian()) {
            human.visible = false;
            monster.visible = false;
            fly(e, limb, amount, age, headYaw, headPitch);
            return;
        }
        Choreo.Phase phase = e.phase();
        float t = e.animTime(age - e.tickCount);
        boolean transforming = phase == Choreo.Phase.TRANSFORM || phase == Choreo.Phase.WEAPON_TRANSFORM;
        boolean showMonster = e.isActive() && !(transforming && t < Choreo.APPEAR);
        human.visible = !showMonster;
        monster.visible = showMonster;

        if (!showMonster) {
            vHead.yRot = headYaw * Mth.DEG_TO_RAD;
            vHead.xRot = headPitch * Mth.DEG_TO_RAD;
            vRight.xRot = Mth.cos(limb * 0.66F) * amount;
            vLeft.xRot = Mth.cos(limb * 0.66F + Mth.PI) * amount;
            if (e.isSmiling() && !transforming) {
                // zambet larg, cap inclinat, saltaret de bucurie
                smile.visible = true;
                nose.y -= 1.2F;
                vHead.zRot = Mth.sin(age * 0.12F) * 0.18F;
                vArms.xRot = -0.75F + Mth.sin(age * 0.35F) * 0.12F;
                human.y = -Math.abs(Mth.sin(age * 0.18F)) * 0.8F;
                return;
            }
            if (e.isTamed() && !transforming) return;
            vHead.zRot = 0.22F;
            float cycle = (age + e.getId() * 13) % 90F;
            if (cycle < 7F) vHead.zRot += Mth.sin(cycle * 2.6F) * 0.7F;
            if (transforming) {
                float k = t / Choreo.APPEAR;
                vHead.zRot += Mth.sin(t * 2.9F) * k * 1.1F;
                vHead.xRot += Mth.sin(t * 3.7F) * k * 0.6F - k * 0.5F;
                vHead.y -= k * 5F;
                vHead.yScale = 1F + k * 0.35F;
                vArms.xRot = -0.75F - k * 1.8F + Mth.sin(t * 4F) * 0.3F * k;
                human.x = Mth.sin(t * 5.1F) * k * 1.2F;
            }
            return;
        }

        float breathe = Mth.sin(age * 0.18F);
        head.zRot = Mth.sin(age * 0.07F) * 0.2F;
        head.xRot = 0.1F + breathe * 0.05F;
        armR.zRot = 0.18F + breathe * 0.04F;
        armL.zRot = -0.18F - breathe * 0.04F;
        foreR.xRot = -0.35F;
        foreL.xRot = -0.35F;
        legR.xRot = -0.25F;
        legL.xRot = -0.25F;
        shinR.xRot = 0.45F;
        shinL.xRot = 0.45F;
        torso.xScale = 1F + breathe * 0.04F;
        jaw.xRot = 0.15F + Math.max(0, breathe) * 0.15F;

        float[] body = Choreo.victim(phase, t);
        float[] feet = Choreo.point(body, -Choreo.HALF);

        switch (phase) {
            case TRANSFORM -> {
                float grow = Mth.clamp((t - Choreo.APPEAR) / 16F, 0F, 1F);
                armR.yScale = armL.yScale = 0.35F + 0.65F * grow;
                float shake = 1F - grow;
                head.zRot += Mth.sin(t * 3.3F) * shake;
                armR.xRot += Mth.sin(t * 2.7F) * shake * 1.5F;
                armL.xRot += Mth.cos(t * 3.1F) * shake * 1.5F;
                if (t > 34) roar(t);
            }
            case WEAPON_TRANSFORM -> {
                // Wind-up, impact si revenire: silueta clara, inspirata de PUNCH1.
                monster.y = Choreo.key(t, 0, 1.5F, 10, -1.8F, 16, -2.6F, 22, 3.8F, 30, 1.2F, 44, 0F);
                monster.z = Choreo.key(t, 0, 0F, 12, 1.5F, 20, -2.4F, 30, -0.8F, 44, 0F);
                torso.yRot = Choreo.key(t, 0, 0F, 12, 0.35F, 22, -0.25F, 34, 0.08F, 44, 0F);
                torso.xRot = Choreo.key(t, 0, 0F, 14, -0.12F, 22, 0.18F, 34, -0.05F, 44, 0F);
                float[] strike = path(t, new float[]{0, 12, 18, 22, 30, 44},
                        new float[][]{{1.2F, 2.6F, 0.6F}, {-0.7F, 4.0F, 0.9F}, {-0.8F, 4.2F, 0.8F},
                                {1.6F, 2.0F, 0F}, {1.0F, 2.4F, 0.3F}, {0.6F, 3.2F, 0.5F}});
                aim(armR, foreR, strike, 1F);
                armL.xRot = Choreo.key(t, 0, -0.2F, 12, -1.2F, 22, -0.45F, 34, -0.3F, 44, -0.2F);
                armL.zRot = Choreo.key(t, 0, -0.2F, 12, -0.9F, 22, -0.45F, 34, -0.25F, 44, -0.2F);
                head.xRot = Choreo.key(t, 0, 0.15F, 12, -0.35F, 22, 0.45F, 34, 0.1F, 44, 0.05F);
                jaw.xRot = Choreo.key(t, 0, 0.1F, 16, 0.65F, 22, 0.2F, 34, 0.35F, 44, 0.1F);
                this.fist(fistR, armR, Choreo.key(t, 0, 0.85F, 14, 1.1F, 22, 1.25F, 34, 0.9F, 44, 0.8F));
            }
            case GRAB -> {
                // se apleaca, apuca, apoi se arcuieste in spate
                monster.y = Choreo.key(t, 0, 0, 10, 5, 16, 6, 32, -1, 40, -2, 44, 0);
                head.xRot = Choreo.key(t, 0, 0, 12, 0.7F, 24, 0.2F, 38, -0.8F, 44, -0.6F);
                jaw.xRot = Choreo.key(t, 10, 0.2F, 36, 1.2F);
                aim(armR, foreR, feet, Choreo.key(t, 2, 0, 14, 1));
                armL.zRot = Choreo.key(t, 0, -0.2F, 14, -1.3F, 40, -0.8F);
                armL.xRot = Choreo.key(t, 0, 0, 14, 0.6F, 38, -1.4F);
                legR.xRot = -0.25F - Choreo.key(t, 0, 0, 12, 0.5F, 36, 0.2F);
                legL.xRot = -0.25F + Choreo.key(t, 0, 0, 12, 0.4F, 36, 0.3F);
            }
            case SLAM -> {
                float crouch = Choreo.key(t, 8, 0, Choreo.SLAM1, 6, 28, 1, 46, -2, Choreo.SLAM2, 7, 66, 1);
                monster.y = crouch;
                monster.z = Choreo.key(t, 8, 0, Choreo.SLAM1, -4, 34, 0, 46, 2, Choreo.SLAM2, -5, 66, 0);
                aim(armR, foreR, feet, 1F);
                aim(armL, foreL, feet, Choreo.key(t, 28, 0, 42, 1));
                head.xRot = Choreo.key(t, 8, -0.6F, Choreo.SLAM1, 0.8F, 32, 0.2F, 46, -0.7F, Choreo.SLAM2, 0.9F);
                jaw.xRot = Choreo.key(t, 8, 1.1F, Choreo.SLAM1, 0.3F, 30, 0.2F, 46, 1.3F, Choreo.SLAM2, 0.4F);
                legR.xRot = -0.25F - crouch * 0.07F;
                legL.xRot = -0.25F + crouch * 0.05F;
            }
            case REGRAB -> {
                aim(armR, foreR, feet, 1F);
                aim(armL, foreL, feet, Choreo.key(t, 0, 1, 8, 0));
                monster.y = Choreo.key(t, 0, 2, 14, 5, 28, 1);
                head.yRot = Choreo.key(t, 0, 0, 12, -1.1F, 28, 0);
            }
            case DRAG -> {
                float step = Mth.sin(t * 0.45F);
                monster.y = 1F - Math.abs(step) * 2.5F;
                aim(armR, foreR, feet, 1F);
                legR.xRot = -0.25F + step * 0.7F;
                legL.xRot = -0.25F - step * 0.7F;
                shinR.xRot = 0.45F + Math.max(0F, -step) * 0.8F;
                shinL.xRot = 0.45F + Math.max(0F, step) * 0.8F;
                torso.zRot = step * 0.08F;
                head.xRot = 0.25F;
                head.yRot = Choreo.key(t % 46F, 0, 0, 8, -1.4F, 18, -1.4F, 26, 0);                          armL.xRot = -step * 0.6F;
            }
            case LIFT -> {
                monster.y = Choreo.key(t, 0, 2, 10, 6, 26, -2, 36, 0);                          aim(armR, foreR, feet, 1F);
                aim(armL, foreL, feet, Choreo.key(t, 0, 0, 12, 1));
                head.xRot = Choreo.key(t, 0, 0.3F, 24, -0.8F, 36, 0.3F);                          jaw.xRot = Choreo.key(t, 0, 0.2F, 24, 1.1F, 36, 0.3F);
            }
            case TRIES -> {
                float push = Choreo.key(t, 4, 0, Choreo.TRY1, 1, 20, 0, 29, 0, Choreo.TRY2, 1, 46, 0, 54, -0.5F, Choreo.TRY3, 1.4F, 72, 0.8F);
                monster.y = push * 4F;
                monster.z = -push * 3F;
                aim(armR, foreR, feet, 1F);
                aim(armL, foreL, feet, 1F);
                head.xRot = 0.2F + push * 0.6F;
                // dupa primele doua incercari se enerveaza
                if (t > 14 && t < 22 || t > 39 && t < 48) {
                    head.zRot = Mth.sin(t * 2.2F) * 0.4F;
                    head.xRot = -0.4F;
                    jaw.xRot = 1.2F;
                }
            }
            case PUNCH1 -> {
                monster.y = Choreo.key(t, 0, 2, 14, -3, 17, -3, Choreo.HIT1, 6, 28, 2);
                monster.z = Choreo.key(t, 0, 0, 16, 3, Choreo.HIT1, -6, 28, -2, 36, 0);
                aim(armL, foreL, feet, Choreo.key(t, 4, 1, 10, 0));
                armL.zRot += Choreo.key(t, 6, 0, 16, -1.2F, 26, -0.4F);
                float[] fist = path(t, new float[]{0, 14, 17, Choreo.HIT1, 24, 30, 36},
                        new float[][]{{1.2F, 2.6F, 0.6F}, {-0.7F, 4.3F, 1.0F}, {-0.8F, 4.4F, 1.0F},
                                {1.6F, 2.05F, 0F}, {1.6F, 1.75F, 0F}, {0.7F, 3.0F, 0.6F}, {0.6F, 3.4F, 0.6F}});
                aim(armR, foreR, fist, 1F);
                this.fist(fistR, armR, Choreo.key(t, 2, 0, 12, 1.15F, Choreo.HIT1, 1.4F, 30, 1F));
                head.xRot = Choreo.key(t, 6, 0.2F, 16, -0.6F, Choreo.HIT1, 0.8F, 30, 0.2F);
                jaw.xRot = Choreo.key(t, 6, 0.3F, 16, 1.3F, Choreo.HIT1, 0.2F);
                torso.yRot = Choreo.key(t, 4, 0, 16, 0.5F, Choreo.HIT1, -0.35F, 34, 0);
            }
            case PUNCH2 -> {
                monster.y = Choreo.key(t, 0, 0, 18, -5, 21, -5, Choreo.HIT2, 7, 36, 4, 44, 0);
                monster.z = Choreo.key(t, 0, 0, 20, 3, Choreo.HIT2, -7, 36, -3, 44, 0);
                float[] times = {0, 16, 20, Choreo.HIT2, Choreo.GONE, 36, 44};
                float[][] right = {{0.6F, 3.4F, 0.6F}, {-0.2F, 4.9F, 0.45F}, {-0.3F, 5.0F, 0.45F},
                        {1.6F, 1.8F, 0.2F}, {1.6F, 1.05F, 0.2F}, {1.5F, 1.3F, 0.3F}, {0.8F, 2.2F, 0.6F}};
                float[] r = path(t, times, right);
                aim(armR, foreR, r, 1F);
                aim(armL, foreL, new float[]{r[0], r[1], -r[2]}, Choreo.key(t, 0, 0, 10, 1));
                float size = Choreo.key(t, 0, 0.8F, 18, 1.5F, Choreo.HIT2, 1.7F, 40, 1F);
                this.fist(fistR, armR, size);
                this.fist(fistL, armL, size);
                head.xRot = Choreo.key(t, 4, 0.2F, 18, -0.9F, Choreo.HIT2, 0.9F, 40, 0.3F);
                jaw.xRot = Choreo.key(t, 4, 0.3F, 18, 1.5F, Choreo.HIT2, 0.2F, 40, 0.5F);
                legR.xRot = -0.25F - Choreo.key(t, 20, 0, Choreo.HIT2, 0.5F, 44, 0);
            }
            case DEVOUR_GRAB -> {
                // Se apleaca si prinde victima intr-o singura miscare fluida.
                monster.y = Choreo.key(t, 0, 0F, 10, -0.8F, 22, -1.35F, 34, -0.45F, 42, 0F);
                monster.z = Choreo.key(t, 0, 0F, 12, 0.9F, 30, -0.35F, 42, 0F);
                torso.xRot = Choreo.key(t, 0, 0F, 12, -0.18F, 28, 0.12F, 42, 0F);
                aim(armR, foreR, feet, Choreo.key(t, 0, 0.2F, 12, 1F, 30, 1F, 42, 0.55F));
                aim(armL, foreL, new float[]{feet[0] + 0.2F, feet[1] + 0.2F, -feet[2]}, 1F);
                head.xRot = Choreo.key(t, 0, 0.1F, 12, -0.35F, 25, -0.55F, 42, -0.25F);
                jaw.xRot = Choreo.key(t, 0, 0.1F, 12, 0.75F, 26, 1.0F, 42, 0.65F);
            }
            case DEVOUR -> {
                float chew = Math.abs(Mth.sin(t * 0.42F));
                monster.y = -0.35F + Mth.sin(t * 0.25F) * 0.08F;
                monster.z = Mth.sin(t * 0.18F) * 0.05F;
                torso.xScale = 1.05F + chew * 0.025F;
                torso.xRot = -0.08F + Mth.sin(t * 0.42F) * 0.05F;
                head.xRot = -0.25F + Mth.sin(t * 0.42F) * 0.07F;
                head.zRot = Mth.sin(t * 0.22F) * 0.04F;
                jaw.xRot = 0.3F + chew * 0.45F;
                armR.zRot = 0.62F + chew * 0.05F;
                armL.zRot = -0.62F - chew * 0.05F;
                armR.xRot = -0.28F + Mth.sin(t * 0.42F) * 0.06F;
                armL.xRot = -0.28F - Mth.sin(t * 0.42F) * 0.06F;
                foreR.xRot = foreL.xRot = -0.35F;
            }
            case SPIT -> {
                head.xRot = Choreo.key(t, 0, -0.7F, 7, 0.8F, 14, -0.2F, 38, 0.1F);
                jaw.xRot = Choreo.key(t, 0, 1.4F, 12, 0.3F, 24, 0.9F, 38, 0.2F);
                armR.zRot = Choreo.key(t, 0, 0.8F, 12, 1.3F, 25, 0.3F);
                armL.zRot = -armR.zRot;
            }
            case AFTER -> {
                if (t > 22F) {
                    roar(t);
                } else {
                    head.xRot = 0.6F;
                    armR.zRot = Choreo.key(t, 0, 0.2F, 10, 0.9F);
                    armL.zRot = -armR.zRot;
                }
            }
            default -> { }
        }
        if (e.isMulti()) sixArms(e, phase, t, feet);
    }

    private void sixArms(StalkerEntity e, Choreo.Phase phase, float t, float[] feet) {
        float grow = phase == Choreo.Phase.TRANSFORM || phase == Choreo.Phase.WEAPON_TRANSFORM
                ? Mth.clamp((t - Choreo.APPEAR) / 20F, 0F, 1F) : 1F;
        for (int i = 0; i < 6; i++) {
            ModelPart arm = arms[i];
            int row = i / 2;
            float side = i % 2 == 0 ? 1F : -1F;
            arm.visible = true;
            arm.y += row * 4F;
            arm.z += row;
            if (phase == Choreo.Phase.TRANSFORM || phase == Choreo.Phase.AFTER) {
                arm.xRot = Mth.sin(t * 0.5F + i) * 0.25F;
                arm.zRot = side * (0.6F + row * 0.55F);
                arm.yScale = 0.2F + 0.8F * grow;
                fores[i].xRot = -0.35F;
            } else {
                float[] slot = e.handSlot(i);
                float[] to = {feet[0], feet[1] + slot[1], slot[2]};
                if (phase == Choreo.Phase.PUNCH1 || phase == Choreo.Phase.PUNCH2) {
                    // toate cele sase lovesc in acelasi timp
                    int hit = phase == Choreo.Phase.PUNCH1 ? Choreo.HIT1 : Choreo.HIT2;
                    to[0] = Choreo.key(t, 0, 1.0F, hit - 6, 0.2F, hit, Choreo.BIN, hit + 6, Choreo.BIN, hit + 12, 0.9F);
                    to[1] = Choreo.key(t, 0, 2.6F, hit - 6, 4.4F, hit - 3, 4.5F, hit, 1.6F, hit + 4, 1.3F, hit + 12, 3.0F) + row * 0.15F;
                    to[2] = side * Choreo.key(t, hit - 4, 0.7F + row * 0.4F, hit, 0.1F + row * 0.2F, hit + 12, 0.6F + row * 0.3F);
                }
                aim(arm, fores[i], to, 1F);
            }
            fist(fists[i], arm, 1.35F * grow);
        }
    }

    private void roar(float t) {
        jaw.xRot = 1.1F + Mth.sin(t * 2.5F) * 0.12F;
        head.xRot = -0.45F;
        head.zRot = Mth.sin(t * 1.9F) * 0.15F;
        armR.zRot = 1.3F;
        armL.zRot = -1.3F;
    }
}
