package com.iustin.thewatcher.network;

import com.iustin.thewatcher.client.ClientHorrorState;
import com.iustin.thewatcher.hallucination.HallucinationType;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record HallucinationPacket(
        HallucinationType type,
        int durationTicks,
        float intensity,
        boolean visualEffectsEnabled,
        boolean audioEnabled,
        boolean cameraEnabled
) {
    public HallucinationPacket {
        if (type == null) {
            throw new IllegalArgumentException("Hallucination type is required.");
        }
        durationTicks = Math.max(1, Math.min(1200, durationTicks));
        intensity = Float.isFinite(intensity) ? Math.max(0.0F, Math.min(1.0F, intensity)) : 0.0F;
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(type.ordinal());
        buffer.writeVarInt(durationTicks);
        buffer.writeFloat(intensity);
        buffer.writeBoolean(visualEffectsEnabled);
        buffer.writeBoolean(audioEnabled);
        buffer.writeBoolean(cameraEnabled);
    }

    public static HallucinationPacket decode(FriendlyByteBuf buffer) {
        int ordinal = buffer.readVarInt();
        int duration = buffer.readVarInt();
        float intensity = buffer.readFloat();
        boolean visualEffectsEnabled = buffer.readBoolean();
        boolean audioEnabled = buffer.readBoolean();
        boolean cameraEnabled = buffer.readBoolean();
        HallucinationType[] types = HallucinationType.values();
        HallucinationType type = ordinal >= 0 && ordinal < types.length
                ? types[ordinal]
                : HallucinationType.DISTANT_FOOTSTEPS;
        return new HallucinationPacket(
                type,
                duration,
                intensity,
                visualEffectsEnabled,
                audioEnabled,
                cameraEnabled
        );
    }

    public static void handle(HallucinationPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientHorrorState.trigger(
                        packet.type(),
                        packet.durationTicks(),
                        packet.intensity(),
                        packet.visualEffectsEnabled(),
                        packet.audioEnabled(),
                        packet.cameraEnabled()
                )
        ));
        context.setPacketHandled(true);
    }
}
