package com.iustin.thewatcher.client;

import com.iustin.thewatcher.TheWatcher;
import com.iustin.thewatcher.hallucination.HallucinationType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(
        modid = TheWatcher.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public final class ClientHorrorEvents {
    private static final int HUD_BAR_WIDTH = 92;
    private static final int HUD_BAR_HEIGHT = 5;

    private ClientHorrorEvents() {
        throw new IllegalStateException("Client event subscriber");
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientHorrorState.tick();
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }

        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();
        var graphics = event.getGuiGraphics();

        if (ClientHorrorState.fearHudVisible()) {
            int left = 10;
            int top = height - 34;
            int value = ClientHorrorState.fearValue();
            int maximum = ClientHorrorState.fearMaximum();
            int filled = (int) Math.round(HUD_BAR_WIDTH * (value / (double) maximum));
            graphics.drawString(
                    minecraft.font,
                    Component.literal("FEAR " + value + "/" + maximum),
                    left,
                    top - 11,
                    0xFFE8E8E8
            );
            graphics.fill(left, top, left + HUD_BAR_WIDTH, top + HUD_BAR_HEIGHT, 0xAA171717);
            if (filled > 0) {
                graphics.fill(left, top, left + filled, top + HUD_BAR_HEIGHT, fearColor(value, maximum));
            }
        }

        if (ClientHorrorState.activeHallucination() != null) {
            float intensity = ClientHorrorState.hallucinationIntensity();
            int alpha = Math.max(0, Math.min(110, (int) (intensity * 90.0F)));
            int color = alpha << 24;
            int edge = Math.max(4, (int) (Math.min(width, height) * 0.035F));
            graphics.fill(0, 0, width, edge, color);
            graphics.fill(0, height - edge, width, height, color);
            graphics.fill(0, 0, edge, height, color);
            graphics.fill(width - edge, 0, width, height, color);

            if (ClientHorrorState.activeHallucination() == HallucinationType.FALSE_SILHOUETTE
                    || ClientHorrorState.activeHallucination() == HallucinationType.SHADOW_GLITCH) {
                int flashAlpha = Math.min(35, alpha / 2);
                graphics.fill(0, 0, width, height, (flashAlpha << 24) | 0x00FFFFFF);
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!ClientHorrorState.cameraEffectsEnabled()
                || Minecraft.getInstance().level == null) {
            return;
        }
        double gameTime = Minecraft.getInstance().level.getGameTime() + event.getPartialTick();
        float intensity = ClientHorrorState.hallucinationIntensity();
        float amplitude = ClientHorrorState.activeHallucination() == HallucinationType.CAMERA_DISTORTION
                ? 2.4F
                : 0.65F;
        event.setRoll(event.getRoll() + (float) Math.sin(gameTime * 0.31D) * amplitude * intensity);
        if (ClientHorrorState.activeHallucination() == HallucinationType.CAMERA_DISTORTION) {
            event.setPitch(event.getPitch() + (float) Math.sin(gameTime * 0.47D) * intensity * 0.45F);
        }
    }

    private static int fearColor(int value, int maximum) {
        double ratio = value / (double) maximum;
        if (ratio >= 0.75D) {
            return 0xFFE53935;
        }
        if (ratio >= 0.4D) {
            return 0xFFFF8F00;
        }
        return 0xFFB0BEC5;
    }
}
