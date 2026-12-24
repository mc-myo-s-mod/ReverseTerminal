package me.myogoo.reverseterminal.network;

import me.myogoo.reverseterminal.ReverseTerminal;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

final class PayloadId {
    private PayloadId() {}

    static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> create(String name) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(ReverseTerminal.MOD_ID, name));
    }
}
