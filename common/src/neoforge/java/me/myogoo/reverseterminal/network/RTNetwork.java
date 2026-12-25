package me.myogoo.reverseterminal.network;

import io.netty.buffer.ByteBuf;
import me.myogoo.reverseterminal.client.RTClientState;
import me.myogoo.reverseterminal.server.RTSessions;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class RTNetwork {
    private RTNetwork() {}

    public record Request(RTRequest value) implements CustomPacketPayload {
        static final Type<Request> TYPE = PayloadId.create("action");
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (buf, packet) -> packet.value.encode(buf), buf -> new Request(RTRequest.decode(buf)));
        @Override public Type<Request> type() { return TYPE; }
    }

    private record Update(RTUpdate value) implements CustomPacketPayload {
        static final Type<Update> TYPE = PayloadId.create("storage");
        static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.of(
                (buf, packet) -> packet.value.encode(buf), buf -> new Update(RTUpdate.decode(buf)));
        @Override public Type<Update> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("5");
        registrar.playToServer(Request.TYPE, Request.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) RTSessions.act(player, packet.value);
        });
        registrar.playToClient(Update.TYPE, Update.CODEC, (packet, context) -> RTClientState.accept(packet.value));
    }

    public static RegistryFriendlyByteBuf buffer(ByteBuf bytes, RegistryAccess registries) {
        return new RegistryFriendlyByteBuf(bytes, registries, ConnectionType.NEOFORGE);
    }

    public static void send(ServerPlayer player, RTUpdate update) {
        PacketDistributor.sendToPlayer(player, new Update(update));
    }
}
