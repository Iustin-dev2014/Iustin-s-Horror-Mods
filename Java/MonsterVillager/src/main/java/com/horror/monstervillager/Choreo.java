package com.horror.monstervillager;

import net.minecraft.util.Mth;

/**
 * Keyframe-urile scenei. Server, client si animatii folosesc aceleasi functii.
 * Jucator: {distanta, inaltime, inclinare, rotire} ale centrului corpului.
 * inclinare 0 = in picioare, 90 = culcat cu capul departe, 180 = cu capul in jos.
 * rotire 0 = in fata creaturii, 180 = in spatele ei.
 */
public final class Choreo {
    public enum Phase {
        NONE(0), TRANSFORM(50), GRAB(44), SLAM(70), REGRAB(30), DRAG(0), LIFT(36),
        TRIES(72), PUNCH1(36), PUNCH2(44), WEAPON_TRANSFORM(44), DEVOUR_GRAB(42),
        DEVOUR(78), SPIT(42), AFTER(60), COLLECT(0);

        public final int length;
        Phase(int length) { this.length = length; }
    }

    public static final int APPEAR = 22, SLAM1 = 18, SLAM2 = 58, TRY1 = 10, TRY2 = 34, TRY3 = 60;
    public static final int HIT1 = 20, HIT2 = 24, GONE = 28;
    public static final float SHOULDER = 2.73F, BIN = 1.6F, HALF = 0.9F;

    /** Perechi (timp, valoare), interpolate lin. */
    public static float key(float t, float... k) {
        if (t <= k[0]) return k[1];
        for (int i = 2; i < k.length; i += 2) {
            if (t <= k[i]) {
                float x = (t - k[i - 2]) / (k[i] - k[i - 2]);
                x = x * x * (3F - 2F * x);
                return Mth.lerp(x, k[i - 1], k[i + 1]);
            }
        }
        return k[k.length - 1];
    }

    private static float[] v(float distance, float up, float tilt, float turn) {
        return new float[]{distance, up, tilt, turn};
    }

    /** Izbitura: porneste incet, loveste tare. */
    private static float[] smash(float t, int hit, float[] from) {
        float x = Mth.clamp((t - hit + 10F) / 10F, 0F, 1F);
        float slow = x * x * x;
        return v(Mth.lerp(x, from[0], 2.6F), Mth.lerp(slow, from[1], 0.42F), Mth.lerp(x * x, from[2], 90F), 0F);
    }

    public static float[] victim(Phase phase, float t) {
        switch (phase) {
            case GRAB:
                return v(key(t, 14, 2.2F, 20, 1.8F, 30, 1.2F, 40, 0.8F),
                        key(t, 14, HALF, 20, 1.1F, 30, 2.7F, 38, 4.2F, 44, 4.0F),
                        key(t, 14, 0, 20, 75, 30, 155, 37, 190, 44, 180), 0F);
            case SLAM: {
                float[] high = v(0.8F, 4.0F, 180F, 0F);
                if (t < SLAM1) return smash(t, SLAM1, high);
                if (t < 30) return v(2.6F, key(t, SLAM1, 0.42F, 22, 0.85F, 27, 0.42F), 90F, 0F);
                if (t < SLAM2 - 10) {
                    return v(key(t, 30, 2.6F, 46, 0.6F),
                            key(t, 30, 0.42F, 44, 4.4F, 48, 4.2F),
                            key(t, 30, 90, 44, 188, 48, 180), 0F);
                }
                if (t < SLAM2) return smash(t, SLAM2, v(0.6F, 4.2F, 180F, 0F));
                return v(2.6F, key(t, SLAM2, 0.42F, 62, 0.8F, 67, 0.42F), 90F, 0F);
            }
            case REGRAB:
                return v(key(t, 6, 2.6F, 26, 2.4F), key(t, 6, 0.42F, 16, 0.75F, 28, 0.42F), 90F,
                        key(t, 6, 0, 28, 180));
            case DRAG:
                return v(2.4F, 0.42F + Math.abs(Mth.sin(t * 0.45F)) * 0.14F,
                        90F + Mth.sin(t * 0.45F) * 4F, 180F + Mth.sin(t * 0.3F) * 7F);
            case LIFT:
                // peste cap, din spate in fata
                return v(key(t, 6, -2.4F, 16, -1.6F, 24, 0.2F, 34, BIN),
                        key(t, 6, 0.42F, 16, 2.6F, 24, 4.4F, 34, 3.1F),
                        key(t, 6, -90, 16, -140, 24, -180), 0F);
            case TRIES:
                return v(key(t, 6, BIN, 10, 1.45F, 22, BIN, 30, BIN, 34, 1.9F, 40, 1.8F, 52, BIN),
                        key(t, 0, 3.1F, 5, 3.35F, TRY1, 2.0F, 14, 2.45F, 22, 3.2F, 29, 3.4F, TRY2, 1.95F,
                                39, 2.4F, 48, 3.5F, 54, 3.7F, TRY3, 1.15F, 64, 1.3F, 68, 1.15F),
                        key(t, 0, 180, TRY1, 162, 15, 188, 22, 180, TRY2, 198, 40, 172, 50, 180), 0F);
            case PUNCH1:
                return v(BIN, key(t, HIT1, 1.15F, HIT1 + 3, 0.68F, 28, 0.84F, 32, 0.76F),
                        key(t, HIT1, 180, 23, 187, 27, 174, 31, 180), 0F);
            case PUNCH2:
                return v(BIN, key(t, HIT2, 0.76F, GONE, 0.0F), 180F, 0F);
            case WEAPON_TRANSFORM:
                // Recul simplu si lizibil, cu dinamica loviturii PUNCH1.
                return v(key(t, 0, 2.2F, 10, 1.45F, 20, 0.95F, 30, 1.15F, 44, 1.5F),
                        key(t, 0, HALF, 10, 1.0F, 20, 1.45F, 30, 1.0F, 44, HALF),
                        key(t, 0, 0F, 12, 12F, 22, 28F, 32, 12F, 44, 0F), 0F);
            case DEVOUR_GRAB:
                // Victima ajunge orizontal fara rotatii repetate.
                return v(key(t, 0, 1.5F, 12, 0.95F, 28, 0.55F, 42, 0.4F),
                        key(t, 0, 2.6F, 14, 2.85F, 30, 2.65F, 42, 2.45F),
                        key(t, 0, 0F, 12, 35F, 28, 75F, 42, 90F), 0F);
            case DEVOUR:
                return v(key(t, 0, 0.4F, 22, 0.2F, 48, 0.05F, 78, -0.05F),
                        key(t, 0, 2.45F, 20, 2.55F, 48, 2.3F, 78, 2.1F),
                        key(t, 0, 90F, 78, 90F), 0F);
            case SPIT:
                return v(0.15F, 2.1F, 90F, 0F);
            case COLLECT:
                // tinute sus, in maini, cat timp le aduna
                return v(1.3F, 2.2F + Mth.sin(t * 0.3F) * 0.15F, 150F + Mth.sin(t * 0.4F) * 10F, 0F);
            default:
                return v(2.2F, HALF, 0F, 0F);
        }
    }

    /** Punct de pe corpul jucatorului: h = -0.9 picioare. Rezultat: {inainte, sus, dreapta}. */
    public static float[] point(float[] v, float h) {
        float tilt = v[2] * Mth.DEG_TO_RAD, turn = v[3] * Mth.DEG_TO_RAD;
        float out = v[0] + h * Mth.sin(tilt);
        return new float[]{out * Mth.cos(turn), v[1] + h * Mth.cos(tilt), out * Mth.sin(turn)};
    }

    /** Forta loviturii in acest tick (0 = nimic). */
    public static float hit(Phase phase, int t) {
        if (phase == Phase.SLAM && (t == SLAM1 || t == SLAM2)) return 1.4F;
        if (phase == Phase.TRIES && (t == TRY1 || t == TRY2)) return 0.7F;
        if (phase == Phase.TRIES && t == TRY3) return 1.0F;
        if (phase == Phase.PUNCH1 && t == HIT1) return 1.6F;
        if (phase == Phase.PUNCH2 && t == HIT2) return 2.0F;
        return 0F;
    }
}
