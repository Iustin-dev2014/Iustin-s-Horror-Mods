package com.horror.monstervillager;

import com.horror.monstervillager.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public class Net {
    private static final String VERSION = "4";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MonsterMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Butoanele din GUI. */
    public enum Action { OPEN, COMMAND, MODE, TRANSFORM, CALL, GIFT, RELEASE, STOP, KILL, KILL_HOSTILES, KILL_MANY, EMOTE, TALK }

    public record ActionMsg(Action action, UUID monster, String arg, int target) {
        static void write(ActionMsg m, FriendlyByteBuf b) {
            b.writeEnum(m.action);
            b.writeUUID(m.monster);
            b.writeUtf(m.arg);
            b.writeInt(m.target);
        }

        static ActionMsg read(FriendlyByteBuf b) {
            return new ActionMsg(b.readEnum(Action.class), b.readUUID(), b.readUtf(), b.readInt());
        }

        static void handle(ActionMsg m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sender = ctx.get().getSender();
                if (sender != null) Pet.handle(sender, m);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record ControlMsg(boolean up, boolean down, boolean boost) {
        static void write(ControlMsg m, FriendlyByteBuf b) {
            b.writeBoolean(m.up());
            b.writeBoolean(m.down());
            b.writeBoolean(m.boost());
        }

        static ControlMsg read(FriendlyByteBuf b) {
            return new ControlMsg(b.readBoolean(), b.readBoolean(), b.readBoolean());
        }

        static void handle(ControlMsg m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sender = ctx.get().getSender();
                if (sender == null) return;
                if (sender.getVehicle() instanceof StalkerEntity stalker
                        && stalker.getControllingPassenger() == sender
                        && stalker.isGuardian() && stalker.isOwner(sender)) {
                    Controls.set(sender.getUUID(), new Controls.State(m.up(), m.down(), m.boost()));
                } else {
                    Controls.clear(sender.getUUID());
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record OpenMsg(UUID monster, int mode, boolean guardian, boolean busy, String info) {
        static void write(OpenMsg m, FriendlyByteBuf b) {
            b.writeUUID(m.monster);
            b.writeInt(m.mode);
            b.writeBoolean(m.guardian);
            b.writeBoolean(m.busy);
            b.writeUtf(m.info);
        }

        static OpenMsg read(FriendlyByteBuf b) {
            return new OpenMsg(b.readUUID(), b.readInt(), b.readBoolean(), b.readBoolean(), b.readUtf());
        }

        static void handle(OpenMsg m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.open(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record LogMsg(Component text) {
        static void write(LogMsg m, FriendlyByteBuf b) { b.writeComponent(m.text); }

        static LogMsg read(FriendlyByteBuf b) { return new LogMsg(b.readComponent()); }

        static void handle(LogMsg m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.log(m.text())));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void register() {
        CHANNEL.registerMessage(0, ActionMsg.class, ActionMsg::write, ActionMsg::read, ActionMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, OpenMsg.class, OpenMsg::write, OpenMsg::read, OpenMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, LogMsg.class, LogMsg::write, LogMsg::read, LogMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3, ControlMsg.class, ControlMsg::write, ControlMsg::read, ControlMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void send(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }
}
