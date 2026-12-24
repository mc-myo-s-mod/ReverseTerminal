package me.myogoo.reverseterminal.network;

import me.myogoo.reverseterminal.RTAction;
import net.minecraft.network.FriendlyByteBuf;

public record RTRequest(int menuId, long session, RTAction action, int entryId) {
    private static final int SLOT_BITS = 12;
    private static final int SLOT_MASK = (1 << SLOT_BITS) - 1;
    private static final int SIGNATURE_MASK = Integer.MAX_VALUE >>> SLOT_BITS;

    public static int playerSlotSelection(int slot, int stackSignature) {
        if (slot < 0 || slot > SLOT_MASK) return -1;
        return ((stackSignature & SIGNATURE_MASK) << SLOT_BITS) | slot;
    }

    public int playerSlot() {
        return action == RTAction.PUT_PLAYER_SLOT && entryId >= 0 ? entryId & SLOT_MASK : -1;
    }

    public boolean matchesPlayerSlot(int stackSignature) {
        return playerSlot() >= 0 && entryId == playerSlotSelection(playerSlot(), stackSignature);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(menuId);
        buffer.writeLong(session);
        buffer.writeEnum(action);
        buffer.writeVarInt(entryId);
    }

    public static RTRequest decode(FriendlyByteBuf buffer) {
        return new RTRequest(buffer.readVarInt(), buffer.readLong(), buffer.readEnum(RTAction.class),
                buffer.readVarInt());
    }
}
