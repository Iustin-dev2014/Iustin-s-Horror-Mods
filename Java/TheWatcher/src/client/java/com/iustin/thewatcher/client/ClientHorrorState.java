package com.iustin.thewatcher.client;

import com.iustin.thewatcher.hallucination.HallucinationType;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public final class ClientHorrorState {
    private static int fearValue;
    private static int fearMaximum = 100;
    private static boolean fearHudVisible;
    private static HallucinationType activeHallucination;
    private static int hallucinationTicks;
    private static float hallucinationIntensity;
    private static boolean visualEffectsEnabled;
    private static boolean cameraEnabled;

    private ClientHorrorState() {
        throw new IllegalStateException("Client state");
    }

    public static void syncFear(int value, int maximum, boolean hudVisible) {
        fearMaximum = Math.max(1, maximum);
        fearValue = Math.max(0, Math.min(fearMaximum, value));
        fearHudVisible = hudVisible;
    }

    public static void trigger(
            HallucinationType type,
            int durationTicks,
            float intensity,
            boolean visualsEnabled,
            boolean audioEnabled,
            boolean cameraEffectsEnabled
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        activeHallucination = type;
        hallucinationTicks = Math.max(1, durationTicks);
        hallucinationIntensity = Math.max(0.0F, Math.min(1.0F, intensity));
        visualEffectsEnabled = visualsEnabled;
        cameraEnabled = cameraEffectsEnabled;

        if (audioEnabled) {
            float pitch = 0.72F + (minecraft.player.getRandom().nextFloat() * 0.22F);
            minecraft.level.playLocalSound(
                    minecraft.player.getX(),
                    minecraft.player.getY(),
                    minecraft.player.getZ(),
                    SoundEvents.AMBIENT_CAVE.get(),
                    SoundSource.AMBIENT,
                    0.65F + hallucinationIntensity * 0.25F,
                    pitch,
                    false
            );
        }
    }

    public static void tick() {
        if (hallucinationTicks > 0) {
            hallucinationTicks--;
            if (hallucinationTicks == 0) {
                activeHallucination = null;
                hallucinationIntensity = 0.0F;
                visualEffectsEnabled = false;
                cameraEnabled = false;
            }
        }
        if (Minecraft.getInstance().level == null) {
            fearHudVisible = false;
            activeHallucination = null;
            hallucinationTicks = 0;
            visualEffectsEnabled = false;
            cameraEnabled = false;
        }
    }

    public static int fearValue() {
        return fearValue;
    }

    public static int fearMaximum() {
        return fearMaximum;
    }

    public static boolean fearHudVisible() {
        return fearHudVisible;
    }

    public static HallucinationType activeHallucination() {
        return activeHallucination;
    }

    public static float hallucinationIntensity() {
        return hallucinationIntensity;
    }

    public static boolean visualEffectsEnabled() {
        return visualEffectsEnabled && activeHallucination != null && hallucinationTicks > 0;
    }

    public static boolean cameraEffectsEnabled() {
        return cameraEnabled && activeHallucination != null && hallucinationTicks > 0;
    }
}
