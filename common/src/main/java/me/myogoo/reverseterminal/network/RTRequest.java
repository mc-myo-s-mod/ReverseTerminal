package me.myogoo.reverseterminal.network;

import me.myogoo.reverseterminal.RTAction;
import net.minecraft.network.FriendlyByteBuf;

public record RTRequest(int menuId, long session, int viewId, RTAction action, int entryId) {
    private static final int SLOT_BITS = 12;
    private static final int SLOT_MASK = (1 << SLOT_BITS) - 1;
    static final int MAX_SLOT_VERSION = Integer.MAX_VALUE >>> SLOT_BITS;

    public static int playerSlotSelection(int slot, int version) {
        if (slot < 0 || slot > SLOT_MASK || version <= 0 || version > MAX_SLOT_VERSION) return -1;
        return (version << SLOT_BITS) | slot;
    }

    public int playerSlot() {
        return action == RTAction.PUT_PLAYER_SLOT && entryId >= 0 ? entryId & SLOT_MASK : -1;
    }

    public boolean matchesPlayerSlot(int version) {
        return playerSlot() >= 0 && entryId == playerSlotSelection(playerSlot(), version);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(menuId);
        buffer.writeLong(session);
        buffer.writeVarInt(viewId);
        buffer.writeEnum(action);
        buffer.writeVarInt(entryId);
    }

    public static RTRequest decode(FriendlyByteBuf buffer) {
        return new RTRequest(buffer.readVarInt(), buffer.readLong(), buffer.readVarInt(), buffer.readEnum(RTAction.class),
                buffer.readVarInt());
    }
}
