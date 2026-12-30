package com.iustin.thewatcher.network;

import com.iustin.thewatcher.client.ClientHorrorState;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record FearSyncPacket(int value, int maximum, boolean hudVisible) {
    public FearSyncPacket {
        if (maximum < 1) {
            throw new IllegalArgumentException("Maximum Fear must be positive.");
        }
        value = Math.max(0, Math.min(maximum, value));
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(value);
        buffer.writeVarInt(maximum);
        buffer.writeBoolean(hudVisible);
    }

    public static FearSyncPacket decode(FriendlyByteBuf buffer) {
        int value = buffer.readVarInt();
        int maximum = Math.max(1, Math.min(1000, buffer.readVarInt()));
        boolean hudVisible = buffer.readBoolean();
        return new FearSyncPacket(value, maximum, hudVisible);
    }

    public static void handle(FearSyncPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientHorrorState.syncFear(packet.value(), packet.maximum(), packet.hudVisible())
        ));
        context.setPacketHandled(true);
    }
}
