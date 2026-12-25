package me.myogoo.reverseterminal.network;

import java.util.Optional;

import io.netty.buffer.ByteBuf;
import me.myogoo.reverseterminal.ReverseTerminal;
import me.myogoo.reverseterminal.client.RTClientState;
import me.myogoo.reverseterminal.server.RTSessions;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class RTNetwork {
    private static final String VERSION = "5";
    private static SimpleChannel channel;

    private RTNetwork() {}

    public static void register() {
        channel = NetworkRegistry.newSimpleChannel(ResourceLocation.fromNamespaceAndPath(ReverseTerminal.MOD_ID, "main"),
                () -> VERSION, VERSION::equals, VERSION::equals);
        channel.registerMessage(0, RTRequest.class, RTRequest::encode, RTRequest::decode, (request, supplier) -> {
            var context = supplier.get();
            var sender = context.getSender();
            if (sender != null) context.enqueueWork(() -> RTSessions.act(sender, request));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(1, RTUpdate.class, RTUpdate::encode, RTUpdate::decode, (update, supplier) -> {
            var context = supplier.get();
            context.enqueueWork(() -> RTClientState.accept(update));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static FriendlyByteBuf buffer(ByteBuf bytes, RegistryAccess registries) {
        return new FriendlyByteBuf(bytes);
    }

    public static void send(ServerPlayer player, RTUpdate update) {
        channel.send(PacketDistributor.PLAYER.with(() -> player), update);
    }

    public static void sendToServer(RTRequest request) {
        channel.sendToServer(request);
    }
}
